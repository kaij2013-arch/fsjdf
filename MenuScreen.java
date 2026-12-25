package ga;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int PER_PAGE = 10;
    private static int page;
    private final GiveawayMod mod;
    private StringWidget status;

    public MenuScreen(GiveawayMod mod) {
        super(Component.literal("Donut Giveaway"));
        this.mod = mod;
    }

    @Override
    protected void init() {
        int x = width / 2 - 154;
        addRenderableWidget(new StringWidget(x, 4, 308, 10, title, font));

        EditBox channel = box(x, 16, "Twitch channel", mod.channel);
        channel.setResponder(v -> mod.channel = v.trim());
        button("Connect", x + 208, 16, 100, () -> {
            if (mod.channel.matches("\\w{3,25}")) mod.connect(mod.channel.toLowerCase());
        });

        EditBox prize = box(x, 40, "Prize, e.g. 5m", mod.prize);
        prize.setResponder(v -> mod.prize = v.trim());
        button("Open entries", x + 208, 40, 100, () -> {
            if (mod.prize.matches("[0-9.]+[kKmMbB]?")) mod.openEntries();
        });

        status = addRenderableWidget(new StringWidget(x, 62, 308, 10, Component.empty(), font));
        tick();

        int count = Games.ALL.size(), pages = (count + PER_PAGE - 1) / PER_PAGE;
        for (int n = 0; n < PER_PAGE && page * PER_PAGE + n < count; n++) {
            int i = page * PER_PAGE + n;
            button((i + 1) + ". " + Games.ALL.get(i).name(), x + (n % 2) * 156, 76 + (n / 2) * 22, 152, () -> play(i));
        }

        button("< Page", x, 188, 74, () -> { page = (page + pages - 1) % pages; rebuildWidgets(); });
        button("Random", x + 78, 188, 74, () -> play((int) (Math.random() * count)));
        button("Stop", x + 156, 188, 74, mod::stop);
        button("Page >", x + 234, 188, 74, () -> { page = (page + 1) % pages; rebuildWidgets(); });
    }

    @Override
    public void tick() {
        if (status != null) status.setMessage(Component.literal(
            mod.playerCount() == 0 ? "No players yet" : mod.playerCount() + " players joined"));
    }

    private void play(int i) {
        if (mod.playerCount() > 0) { onClose(); mod.start(i); }
    }

    private EditBox box(int x, int y, String hint, String value) {
        EditBox b = new EditBox(font, x, y, 204, 20, Component.literal(hint));
        b.setMaxLength(25);
        b.setHint(Component.literal(hint));
        b.setValue(value);
        return addRenderableWidget(b);
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
    }
}
