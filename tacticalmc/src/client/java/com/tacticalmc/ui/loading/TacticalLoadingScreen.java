package com.tacticalmc.ui.loading;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import com.tacticalmc.ui.TacticalUiKit;

import java.util.Locale;

/**
 * The B4C TaxtixleMC loading screen: a full-bleed {@link TacticalUiKit} layout
 * showing the map, the side, the roster size and the server, with a bar that
 * sweeps while the handshake runs and fills as chunks arrive.
 *
 * <p>No vanilla widgets, no {@code renderBackground}: the vanilla
 * {@code DownloadingTerrainScreen} keeps running its own logic while this
 * screen replaces its drawing (see {@code DownloadingTerrainScreenMixin}).
 */
@Environment(EnvType.CLIENT)
public final class TacticalLoadingScreen extends Screen {
    private static final int BAR_WIDTH = 480;
    private static final int BAR_HEIGHT = 10;
    private static final int BAR_X = (TacticalUiKit.CANVAS_WIDTH - BAR_WIDTH) / 2;
    private static final int BAR_Y = 400;
    private static final int SWEEP_SEGMENT = BAR_WIDTH / 4;
    private static final String FALLBACK_MAP = "MATCH";

    private final LoadingScreenState state;

    public TacticalLoadingScreen(LoadingScreenState state) {
        super(Text.literal("Loading match"));
        this.state = state;
    }

    @Override
    protected void init() {
        // No widgets: every element is drawn by TacticalUiKit.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        LoadingScreenState.Phase phase = this.state.phase();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            kit.dim(TacticalUiKit.BACKDROP);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 4, TacticalUiKit.ACCENT);

            kit.logo(48, 26, 40);
            kit.text("B4C TAXTIXLEMC", 100, 34, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT);
            kit.textRight(this.state.mode() + "  //  6v6", 1232, 40,
                    TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            kit.rule(48, 78, 1184, 2, TacticalUiKit.ACCENT);

            String map = this.state.mapId().isBlank() ? FALLBACK_MAP : this.state.mapId();
            kit.rule(500, 224, 280, 3, TacticalUiKit.ACCENT);
            kit.textCentered(map.toUpperCase(Locale.ROOT), 640, 242,
                    TacticalUiKit.FONT_DISPLAY, TacticalUiKit.TEXT);
            kit.textCentered("HOSTAGE RESCUE", 640, 300, TacticalUiKit.FONT_SECTION,
                    TacticalUiKit.TEXT_MUTED);
            kit.rule(500, 322, 280, 2, 0x332FA8FF);

            if (!this.state.team().isBlank()) {
                kit.textCentered(this.state.team(), 640, 338,
                        TacticalUiKit.FONT_TITLE, teamColor(this.state.team()));
            }
            kit.textCentered(phaseLabel(phase), 640, 364, TacticalUiKit.FONT_SECTION,
                    phase == LoadingScreenState.Phase.FAILED ? TacticalUiKit.DANGER : TacticalUiKit.TEXT_MUTED);

            TacticalUiKit.Rect bar = new TacticalUiKit.Rect(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT);
            if (phase == LoadingScreenState.Phase.CONNECTING) {
                kit.bar(bar, 0.0F);
                kit.rule(BAR_X + (float) this.state.sweep() * (BAR_WIDTH - SWEEP_SEGMENT), BAR_Y,
                        SWEEP_SEGMENT, BAR_HEIGHT, TacticalUiKit.ACCENT);
            } else {
                kit.bar(bar, this.state.progress());
                kit.textRight(Math.round(this.state.progress() * 100.0F) + "%",
                        BAR_X + BAR_WIDTH, BAR_Y + 18, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
            }

            if (!this.state.address().isBlank()) {
                kit.textCentered(this.state.address() + "  //  " + this.state.players() + " PLAYERS",
                        640, 436, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
            }

            kit.textCentered(
                    phase == LoadingScreenState.Phase.CONNECTING
                            ? "CONTACTING THE MATCH SERVER"
                            : "PREPARING THE ARENA",
                    640, 660, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void close() {
        // The vanilla screen owns the transition; this screen is only a renderer.
    }

    private String phaseLabel(LoadingScreenState.Phase phase) {
        return switch (phase) {
            case CONNECTING -> "CONNECTING TO THE MATCH SERVER";
            case LOADING -> "LOADING THE ARENA";
            case READY -> "READY";
            case FAILED -> this.state.message().isBlank() ? "COULD NOT JOIN THE MATCH" : this.state.message();
            case IDLE -> "PREPARING";
        };
    }

    private static int teamColor(String team) {
        if ("ATTACKERS".equals(team)) {
            return TacticalUiKit.ATTACKERS;
        }
        if ("DEFENDERS".equals(team)) {
            return TacticalUiKit.DEFENDERS;
        }
        return TacticalUiKit.ACCENT;
    }
}
