package ga;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Custom-drawn client-side control panel. */
public class MenuScreen extends Screen {
    private static final int W = 316, H = 232, PER_PAGE = 20;
    private static final int BG = 0xF01A1220, SIDE = 0xFF241830, PINK = 0xFFFF6FAE,
        DARK = 0xFF35244A, WHITE = 0xFFFFFFFF, GREY = 0xFFB9A8C9;
    private static int page;

    private record Tile(int x, int y, int w, String label, Runnable action) {
        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 15; }
    }

    private final GiveawayMod mod;
    private final List<Tile> tiles = new ArrayList<>();
    private int left, top;

    public MenuScreen(GiveawayMod mod) {
        super(Component.literal("Donut Giveaway"));
        this.mod = mod;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        tiles.clear();

        EditBox channel = box(top + 34, "Twitch name", mod.channel);
        channel.setResponder(v -> mod.channel = v.trim());
        tile(left + 8, top + 52, 96, "Connect", () -> {
            if (mod.channel.matches("\\w{3,25}")) mod.connect(mod.channel.toLowerCase());
        });

        EditBox prize = box(top + 84, "Prize e.g. 5m", mod.prize);
        prize.setResponder(v -> mod.prize = v.trim());
        tile(left + 8, top + 102, 96, "Open entries", () -> {
            if (mod.prize.matches("[0-9.]+[kKmMbB]?")) mod.openEntries();
        });

        int count = Games.ALL.size(), pages = (count + PER_PAGE - 1) / PER_PAGE;
        tile(left + 8, top + 170, 96, "Random game", () -> play((int) (Math.random() * count)));
        tile(left + 8, top + 190, 96, "Stop", mod::stop);
        tile(left + 8, top + 210, 96, "Close", this::onClose);

        for (int n = 0; n < PER_PAGE && page * PER_PAGE + n < count; n++) {
            int i = page * PER_PAGE + n;
            tile(left + 116 + (n % 2) * 98, top + 26 + (n / 2) * 18, 94, Games.ALL.get(i).name(), () -> play(i));
        }
        tile(left + 116, top + 210, 40, "<", () -> turn(pages - 1, pages));
        tile(left + 268, top + 210, 40, ">", () -> turn(1, pages));
    }

    private void turn(int step, int pages) {
        page = (page + step) % pages;
        rebuildWidgets();
    }

    private void play(int i) {
        if (mod.playerCount() > 0) { onClose(); mod.start(i); }
    }

    private EditBox box(int y, String hint, String value) {
        EditBox b = new EditBox(font, left + 8, y, 96, 15, Component.literal(hint));
        b.setMaxLength(25);
        b.setHint(Component.literal(hint));
        b.setValue(value);
        return addRenderableWidget(b);
    }

    private void tile(int x, int y, int w, String label, Runnable action) {
        tiles.add(new Tile(x, y, w, label, action));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, PINK);
        g.fill(left, top, left + W, top + H, BG);
        g.fill(left, top, left + 112, top + H, SIDE);
        g.centeredText(font, "DONUT GIVEAWAY", left + 56, top + 10, PINK);
        g.text(font, "Twitch", left + 8, top + 23, GREY);
        g.text(font, "Prize", left + 8, top + 73, GREY);
        g.centeredText(font, mod.playerCount() + " joined", left + 56, top + 130, WHITE);
        g.centeredText(font, "!join McName", left + 56, top + 144, GREY);
        g.centeredText(font, "PICK A GAME", left + 212, top + 10, WHITE);
        int pages = (Games.ALL.size() + PER_PAGE - 1) / PER_PAGE;
        g.centeredText(font, "Page " + (page + 1) + " / " + pages, left + 212, top + 214, GREY);

        for (Tile t : tiles) {
            boolean hover = t.over(mouseX, mouseY);
            g.fill(t.x(), t.y(), t.x() + t.w(), t.y() + 15, hover ? PINK : DARK);
            g.centeredText(font, t.label(), t.x() + t.w() / 2, t.y() + 4, WHITE);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Tile t : tiles) {
                if (t.over(event.x(), event.y())) { t.action().run(); return true; }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
