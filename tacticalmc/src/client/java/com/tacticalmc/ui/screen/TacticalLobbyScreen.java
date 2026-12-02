package com.tacticalmc.ui.screen;

import com.tacticalmc.arena.MapCatalog;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The multiplayer lobby: the queue card from the HUD spec (640x330 at
 * 320,150), drawn entirely with {@link TacticalUiKit} and driven by
 * {@link ClientMatchmaking}. FIND MATCH joins the coordinator queue, LEAVE
 * QUEUE abandons it, and the seat grid fills from the coordinator's counts.
 *
 * <p>When the socket reports a match, {@code ClientMatchmaking} swaps in the
 * countdown screen by itself; this screen only shows the transition first.
 */
@Environment(EnvType.CLIENT)
public final class TacticalLobbyScreen extends Screen {
    private static final int PANEL_X = 320;
    private static final int PANEL_Y = 150;
    private static final int PANEL_WIDTH = 640;
    private static final int PANEL_HEIGHT = 330;
    private static final int COUNT_Y = 232;
    private static final int BAR_X = 400;
    private static final int BAR_Y = 316;
    private static final int BAR_WIDTH = 480;
    private static final int BAR_HEIGHT = 10;
    private static final int SEAT_Y = 344;
    private static final int SEAT_SIZE = 26;
    private static final int SEAT_GAP = 6;
    private static final int STATUS_Y = 388;
    private static final int BUTTON_Y = 418;
    private static final int BUTTON_HEIGHT = 36;
    private static final int MAP_STRIP_X = 48;
    private static final int MAP_STRIP_Y = 514;
    private static final int MAP_STRIP_WIDTH = 1184;
    private static final int MAP_STRIP_HEIGHT = 108;
    private static final int MAP_CARD_WIDTH = 252;
    private static final int MAP_CARD_GAP = 12;

    private static final TacticalUiKit.Rect PRIMARY =
            new TacticalUiKit.Rect(440, BUTTON_Y, 240, BUTTON_HEIGHT);
    private static final TacticalUiKit.Rect SECONDARY =
            new TacticalUiKit.Rect(700, BUTTON_Y, 140, BUTTON_HEIGHT);

    private final Screen parent;
    private int mapScroll;
    private String selectedMap = MapCatalog.ids().get(0);

    public TacticalLobbyScreen(Screen parent) {
        super(Text.literal("Multiplayer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // No widgets: every element is drawn by TacticalUiKit.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        LobbyStatus.View view = view();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            kit.dim(TacticalUiKit.BACKDROP);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 4, TacticalUiKit.ACCENT);

            kit.logo(48, 22, 42);
            kit.text("MULTIPLAYER", 104, 18, TacticalUiKit.FONT_DISPLAY, TacticalUiKit.TEXT);
            kit.text("B4C TAXTIXLEMC", 104, 66, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
            kit.textRight("QUICK MATCH  //  HOSTAGE RESCUE", 1232, 34,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(48, 90, 1184, 2, TacticalUiKit.ACCENT);
            kit.textCentered("COORDINATOR  " + endpoint(), 640, 118,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);

            kit.panel(new TacticalUiKit.Rect(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT));
            kit.cornerTicks(new TacticalUiKit.Rect(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT),
                    18, 0x803EA6FF);
            kit.text("QUICK MATCH  //  HOSTAGE RESCUE", PANEL_X + 32, PANEL_Y + 24,
                    TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            kit.textRight("6v6", PANEL_X + PANEL_WIDTH - 32, PANEL_Y + 24,
                    TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_DIM);

            kit.textCentered(view.filledSeats() + " / " + view.totalSeats(), 640, COUNT_Y,
                    TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);
            kit.textCentered("PLAYERS IN QUEUE", 640, COUNT_Y + 40,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);

            kit.bar(new TacticalUiKit.Rect(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT), view.progress());

            drawSeats(kit, view);
            kit.textCentered(view.status(), 640, STATUS_Y,
                    TacticalUiKit.FONT_BODY, toneColor(view.tone()));

            kit.button(PRIMARY, view.primaryLabel(),
                    buttonState(view.primaryEnabled(), PRIMARY, canvas, mouseX, mouseY));
            kit.button(SECONDARY, "BACK",
                    buttonState(true, SECONDARY, canvas, mouseX, mouseY));

            drawMapStrip(kit, mouseX, mouseY);
            kit.text(view.hint(), 48, 676, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(endpoint(), 1232, 676, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        }
    }

    /** The horizontal map rail: every bundled map can be scrolled through and selected. */
    private void drawMapStrip(TacticalUiKit kit, int mouseX, int mouseY) {
        kit.text("DEPLOYMENT MAPS", MAP_STRIP_X, MAP_STRIP_Y - 28,
                TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
        kit.textRight("SCROLL TO BROWSE  //  " + MapCatalog.ENTRIES.size() + " INSTALLED",
                1232, MAP_STRIP_Y - 26, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        TacticalUiKit.Canvas canvas = kit.canvas();
        kit.clip(new TacticalUiKit.Rect(MAP_STRIP_X, MAP_STRIP_Y,
                MAP_STRIP_WIDTH, MAP_STRIP_HEIGHT));
        int x = MAP_STRIP_X - this.mapScroll;
        for (MapCatalog.Entry entry : MapCatalog.ENTRIES) {
            int cardX = x;
            if (cardX + MAP_CARD_WIDTH > MAP_STRIP_X
                    && cardX < MAP_STRIP_X + MAP_STRIP_WIDTH) {
                boolean selected = entry.id().equals(this.selectedMap);
                boolean hovered = new TacticalUiKit.Rect(cardX, MAP_STRIP_Y,
                        MAP_CARD_WIDTH, MAP_STRIP_HEIGHT).contains(canvas, mouseX, mouseY);
                int border = selected ? TacticalUiKit.ACCENT
                        : hovered ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.BORDER;
                int fill = selected ? 0xFF1C3448 : hovered ? 0xFF20262D : 0xFF121A22;
                kit.panel(new TacticalUiKit.Rect(cardX, MAP_STRIP_Y,
                        MAP_CARD_WIDTH, MAP_STRIP_HEIGHT), fill, border,
                        selected ? TacticalUiKit.ACCENT : 0);
                kit.text(shortName(entry.name(), MAP_CARD_WIDTH - 28, kit),
                        cardX + 14, MAP_STRIP_Y + 16, TacticalUiKit.FONT_SECTION,
                        selected ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_MUTED);
                kit.text("HOSTAGE RESCUE", cardX + 14, MAP_STRIP_Y + 48,
                        TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
                kit.text(selected ? "SELECTED" : "READY", cardX + 14,
                        MAP_STRIP_Y + MAP_STRIP_HEIGHT - 26, TacticalUiKit.FONT_BODY,
                        selected ? TacticalUiKit.ACCENT : TacticalUiKit.SUCCESS);
            }
            x += MAP_CARD_WIDTH + MAP_CARD_GAP;
        }
        kit.unclip();
        int maxScroll = mapScrollLimit();
        if (maxScroll > 0) {
            int trackWidth = 160;
            float fraction = (float) this.mapScroll / (float) maxScroll;
            int thumbX = MAP_STRIP_X + Math.round((MAP_STRIP_WIDTH - trackWidth) * fraction);
            kit.rule(MAP_STRIP_X, MAP_STRIP_Y + MAP_STRIP_HEIGHT + 8,
                    MAP_STRIP_WIDTH, 1.0F, TacticalUiKit.TRACK);
            kit.rule(thumbX, MAP_STRIP_Y + MAP_STRIP_HEIGHT + 7,
                    trackWidth, 3.0F, TacticalUiKit.ACCENT);
        }
    }

    private int mapScrollLimit() {
        int total = MapCatalog.ENTRIES.size() * MAP_CARD_WIDTH
                + (MapCatalog.ENTRIES.size() - 1) * MAP_CARD_GAP;
        return Math.max(0, total - MAP_STRIP_WIDTH);
    }

    private static String shortName(String name, int maxWidth, TacticalUiKit kit) {
        if (kit.textWidth(name, TacticalUiKit.FONT_SECTION) <= maxWidth) {
            return name;
        }
        String shortened = name;
        while (shortened.length() > 3
                && kit.textWidth(shortened + "...", TacticalUiKit.FONT_SECTION) > maxWidth) {
            shortened = shortened.substring(0, shortened.length() - 1);
        }
        return shortened + "...";
    }

    private void drawSeats(TacticalUiKit kit, LobbyStatus.View view) {
        int seats = view.totalSeats();
        int rowWidth = seats * SEAT_SIZE + (seats - 1) * SEAT_GAP;
        int startX = (TacticalUiKit.CANVAS_WIDTH - rowWidth) / 2;
        for (int index = 0; index < seats; index++) {
            TacticalUiKit.Rect seat = new TacticalUiKit.Rect(
                    startX + index * (SEAT_SIZE + SEAT_GAP), SEAT_Y, SEAT_SIZE, SEAT_SIZE);
            boolean filled = index < view.filledSeats();
            kit.panel(seat, filled ? 0xFF1C3448 : 0xFF121A22,
                    filled ? TacticalUiKit.ACCENT : TacticalUiKit.BORDER, 0);
            if (filled) {
                kit.rule(seat.x() + 5, seat.bottom() - 6, SEAT_SIZE - 10, 2, TacticalUiKit.ACCENT);
            }
        }
    }

    private LobbyStatus.View view() {
        ClientMatchCache cache = ClientMatchmaking.get().cache();
        ModConfigs.Config config = ModConfigs.get();
        return LobbyStatus.of(
                cache.phase(),
                cache.queueCount(),
                cache.queueNeeded(),
                cache.queuePosition(),
                cache.message(),
                config.minPlayersToStart);
    }

    private static String endpoint() {
        ModConfigs.Config config = ModConfigs.get();
        return config.matchmakingHost + ":" + config.matchmakingPort;
    }

    private static TacticalUiKit.ButtonState buttonState(
            boolean enabled, TacticalUiKit.Rect rect, TacticalUiKit.Canvas canvas, int mouseX, int mouseY) {
        if (!enabled) {
            return TacticalUiKit.ButtonState.DISABLED;
        }
        return rect.contains(canvas, mouseX, mouseY)
                ? TacticalUiKit.ButtonState.HOVERED
                : TacticalUiKit.ButtonState.NORMAL;
    }

    private static int toneColor(LobbyStatus.Tone tone) {
        return switch (tone) {
            case ALERT -> TacticalUiKit.DANGER;
            case SUCCESS -> TacticalUiKit.SUCCESS;
            case NEUTRAL -> TacticalUiKit.TEXT_MUTED;
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        LobbyStatus.View view = view();
        double localX = (mouseX - canvas.offsetX()) / canvas.scale();
        double localY = (mouseY - canvas.offsetY()) / canvas.scale();
        if (localY >= MAP_STRIP_Y && localY <= MAP_STRIP_Y + MAP_STRIP_HEIGHT
                && localX >= MAP_STRIP_X && localX <= MAP_STRIP_X + MAP_STRIP_WIDTH) {
            int index = (int) ((localX + this.mapScroll - MAP_STRIP_X)
                    / (MAP_CARD_WIDTH + MAP_CARD_GAP));
            if (index >= 0 && index < MapCatalog.ENTRIES.size()) {
                this.selectedMap = MapCatalog.ENTRIES.get(index).id();
                return true;
            }
        }
        if (PRIMARY.contains(canvas, mouseX, mouseY)) {
            if (view.primaryEnabled()) {
                activate(view);
            }
            return true;
        }
        if (SECONDARY.contains(canvas, mouseX, mouseY)) {
            close();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        TacticalUiKit.Canvas canvas = TacticalUiKit.Canvas.fit(this.width, this.height);
        double localX = (mouseX - canvas.offsetX()) / canvas.scale();
        double localY = (mouseY - canvas.offsetY()) / canvas.scale();
        if (localX >= MAP_STRIP_X && localX <= MAP_STRIP_X + MAP_STRIP_WIDTH
                && localY >= MAP_STRIP_Y - 34
                && localY <= MAP_STRIP_Y + MAP_STRIP_HEIGHT + 18) {
            this.mapScroll = Math.max(0, Math.min(mapScrollLimit(),
                    this.mapScroll - (int) Math.round(amount * 84.0D)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            LobbyStatus.View view = view();
            if (view.primaryEnabled()) {
                activate(view);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Leaving the screen always leaves the queue. */
    @Override
    public void close() {
        ClientMatchmaking matchmaking = ClientMatchmaking.get();
        if (matchmaking.isQueueing()) {
            matchmaking.cancelQueueing();
        }
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void activate(LobbyStatus.View view) {
        switch (view.action()) {
            case FIND_MATCH -> ClientMatchmaking.get().startQueueing(this);
            case LEAVE_QUEUE -> ClientMatchmaking.get().cancelQueueing();
            case NONE -> {
                // The phase does not accept input; the label says so.
            }
        }
    }
}
