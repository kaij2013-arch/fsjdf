package ga;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.SSLSocketFactory;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class GiveawayMod implements ClientModInitializer {
    private static final Pattern MSG = Pattern.compile("^:(\\w+)!\\S+ PRIVMSG #\\w+ :(.*)$");
    private static final Pattern JOIN = Pattern.compile("(?i)^!join\\s+(\\.?[A-Za-z0-9_]{3,16})$");

    // game state is only touched on the client thread
    private final Map<String, String> players = new LinkedHashMap<>(); // twitch -> minecraft name
    private final Map<String, String> answers = new LinkedHashMap<>();
    private Games.Round round;
    private int ticks;
    private boolean open;
    String prize = "";
    String channel = "";
    private boolean openMenu;
    private volatile Socket socket;
    private volatile int session;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(literal("ga")
            .then(literal("connect").then(argument("channel", StringArgumentType.word()).executes(c -> {
                channel = StringArgumentType.getString(c, "channel"); connect(channel.toLowerCase()); return 1; })))
            .then(literal("open").then(argument("prize", StringArgumentType.word()).executes(c -> {
                prize = StringArgumentType.getString(c, "prize");
                openEntries(); return 1; })))
            .then(literal("menu").executes(c -> { openMenu = true; return 1; }))
            .then(literal("random").executes(c -> { start(new Random().nextInt(Games.ALL.size())); return 1; }))
            .then(literal("start").then(argument("game", IntegerArgumentType.integer(1, Games.ALL.size())).executes(c -> {
                start(IntegerArgumentType.getInteger(c, "game") - 1); return 1; })))
            .then(literal("list").executes(c -> {
                for (int i = 0; i < Games.ALL.size(); i++) say((i + 1) + ". " + Games.ALL.get(i).name()); return 1; }))
            .then(literal("stop").executes(c -> { stop(); return 1; }))));

        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.donutgiveaway.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) openMenu = true;
            if (openMenu) { openMenu = false; mc.gui.setScreen(new MenuScreen(this)); }
            if (round == null || --ticks > 0) return;
            Games.Round r = round;
            if (r.instant() != null) { round = null; say("Time's up! Answer: " + r.reveal()); }
            else { String w = r.end().apply(answers); say("Result: " + r.reveal()); win(w); }
        });
    }

    void openEntries() {
        players.clear(); round = null; open = true;
        say("GIVEAWAY " + prize + "! Type !join YourMinecraftName in Twitch chat");
    }

    void stop() { round = null; open = false; say("Stopped."); }

    int playerCount() { return players.size(); }

    void start(int i) {
        if (players.isEmpty()) { say("Nobody has joined yet. Use /ga open <prize> first."); return; }
        Games.Game g = Games.ALL.get(i);
        open = false;
        answers.clear();
        round = g.make().get();
        ticks = g.seconds() * 20;
        say("== " + g.name() + " (" + g.seconds() + "s, " + players.size() + " players) ==");
        say(round.prompt());
    }

    private void chat(String user, String text) {
        Matcher j = JOIN.matcher(text);
        if (open && j.matches()) {
            if (players.put(user, j.group(1)) == null) say(user + " joined (" + players.size() + ")");
            return;
        }
        if (round == null || !players.containsKey(user)) return;
        if (round.instant() != null) { if (round.instant().test(text)) win(user); }
        else if (text.matches(round.valid())) answers.put(user, text);
    }

    private void win(String user) {
        round = null;
        if (user == null) { say("No winner this round."); return; }
        String name = players.get(user);
        String command = "/pay " + name + " " + prize;
        say("WINNER: " + user + " (" + name + ")");
        show(Component.literal("[Click to fill in " + command + "]")
            .withStyle(s -> s.withUnderlined(true).withClickEvent(new ClickEvent.SuggestCommand(command))));
    }

    private static void say(String s) { show(Component.literal("[GA] " + s)); }
    private static void show(Component c) {
        var p = Minecraft.getInstance().player;
        if (p != null) p.sendSystemMessage(c); // only you see this; nothing is sent to the server
    }

    /** Anonymous, read-only Twitch chat connection, so no token is needed. */
    void connect(String channel) {
        int mine = ++session;
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        Thread t = new Thread(() -> {
            while (mine == session) {
                try (Socket s = SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697)) {
                    socket = s;
                    var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    var out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                    out.print("NICK justinfan" + (10000 + new Random().nextInt(80000)) + "\r\nJOIN #" + channel + "\r\n");
                    out.flush();
                    tell("Connecting to #" + channel);
                    for (String line; mine == session && (line = in.readLine()) != null; ) {
                        if (line.startsWith("PING")) { out.print("PONG :tmi.twitch.tv\r\n"); out.flush(); continue; }
                        Matcher m = MSG.matcher(line);
                        if (m.matches()) {
                            String user = m.group(1), text = m.group(2).replace("\uDB40\uDC00", "").trim();
                            Minecraft.getInstance().execute(() -> chat(user, text));
                        }
                    }
                } catch (IOException e) {
                    if (mine == session) tell("Twitch connection lost, retrying...");
                }
                try { Thread.sleep(5000); } catch (InterruptedException e) { return; }
            }
        }, "twitch-chat");
        t.setDaemon(true);
        t.start();
    }

    private static void tell(String s) { Minecraft.getInstance().execute(() -> say(s)); }
}
