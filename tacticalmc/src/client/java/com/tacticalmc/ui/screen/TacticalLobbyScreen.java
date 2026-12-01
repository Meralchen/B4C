package com.tacticalmc.ui.screen;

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

    private static final TacticalUiKit.Rect PRIMARY =
            new TacticalUiKit.Rect(440, BUTTON_Y, 240, BUTTON_HEIGHT);
    private static final TacticalUiKit.Rect SECONDARY =
            new TacticalUiKit.Rect(700, BUTTON_Y, 140, BUTTON_HEIGHT);

    private final Screen parent;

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

            kit.text("TACTICAL MC", 48, 40, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_MUTED);
            kit.textRight("MULTIPLAYER  //  QUICK MATCH", 1232, 40,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(48, 70, 1184, 1, 0x1AFFFFFF);
            kit.textCentered("COORDINATOR  " + endpoint(), 640, 108,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);

            kit.panel(new TacticalUiKit.Rect(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT));
            kit.text("QUICK MATCH  //  HOSTAGE RESCUE", PANEL_X + 32, PANEL_Y + 24,
                    TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_MUTED);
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

            kit.text(view.hint(), 48, 676, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.textRight(endpoint(), 1232, 676, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        }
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
