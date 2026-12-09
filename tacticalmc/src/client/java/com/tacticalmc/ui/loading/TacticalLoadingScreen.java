package com.tacticalmc.ui.loading;

import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * The B4C TaxtixleMC loading screen.
 *
 * <p>A full-bleed Minecraft spruce forest with a dark cinematic tint, the
 * map/side typeset large over it, and a circular round loader in the
 * bottom-left corner. The vanilla {@code DownloadingTerrainScreen} keeps its own
 * logic; this only replaces the drawing.
 */
@Environment(EnvType.CLIENT)
public final class TacticalLoadingScreen extends Screen {
    private static final String FALLBACK_MAP = "MATCH";
    private static final Identifier FOREST =
            TacticalUiKit.asset("textures/ui/loading_forest.jpg");

    private static final float LOADER_X = 92.0F;
    private static final float LOADER_Y = 636.0F;
    private static final float LOADER_RADIUS = 30.0F;
    private static final int LOADER_SEGMENTS = 16;

    private final LoadingScreenState state;

    public TacticalLoadingScreen(LoadingScreenState state) {
        super(Text.literal("Loading match"));
        this.state = state;
    }

    @Override
    protected void init() {
        // Every element is drawn by TacticalUiKit.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderVideo(context);
    }

    // ------------------------------------------------------------------ video

    private void renderVideo(DrawContext context) {
        LoadingScreenState.Phase phase = this.state.phase();
        String map = this.state.mapId().isBlank() ? FALLBACK_MAP : this.state.mapId();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, this.width, this.height)) {
            // Full-bleed image and a top-down cinematic tint so white type stays legible.
            kit.image(FOREST, new TacticalUiKit.Rect(0, 0,
                    TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT));
            kit.context().fillGradient(0, 0, TacticalUiKit.CANVAS_WIDTH, TacticalUiKit.CANVAS_HEIGHT,
                    0x25203128, 0xA8070B09);
            kit.dim(0x14000000);
            kit.context().fillGradient(0, 0, TacticalUiKit.CANVAS_WIDTH, 190,
                    0xB3070B09, 0x00070B09);
            kit.rule(0, 0, TacticalUiKit.CANVAS_WIDTH, 3, 0xCCD8F5EC);

            kit.logo(48, 28, 38);
            kit.text("B4C", 96, 28, TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
            kit.text("TAXTIXLEMC", 96, 52, TacticalUiKit.FONT_VIDEO_BODY, 0xCCE8F3EE);
            kit.textRight(this.state.mode() + "  //  6v6", 1232, 36,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCE8F3EE);

            // The objective and map are the hero, not a centered modal.
            kit.text("HOSTAGE RESCUE", 64, 388, TacticalUiKit.FONT_VIDEO_SECTION, 0xCCE8F3EE);
            kit.text(map.toUpperCase(Locale.ROOT), 62, 410, TacticalUiKit.FONT_VIDEO_DISPLAY,
                    TacticalUiKit.TEXT);
            kit.rule(64, 466, 250, 3, 0xCCBDEBDF);

            // The footage's map intro names both sides before the round number
            // (frame 5:55): ATTACKERS vs DEFENDERS over the map name.
            kit.text("ATTACKERS", 64, 476, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.ATTACKERS);
            kit.text("vs", 64 + kit.textWidth("ATTACKERS", TacticalUiKit.FONT_VIDEO_BODY) + 8, 476,
                    TacticalUiKit.FONT_VIDEO_BODY, 0xCCD3E0DA);
            kit.text("DEFENDERS", 64 + kit.textWidth("ATTACKERS", TacticalUiKit.FONT_VIDEO_BODY)
                            + 8 + kit.textWidth("vs", TacticalUiKit.FONT_VIDEO_BODY) + 8, 476,
                    TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.DEFENDERS);

            if (!this.state.team().isBlank()) {
                kit.text(this.state.team(), 64, 500, TacticalUiKit.FONT_VIDEO_TITLE,
                        teamColor(this.state.team()));
            }
            kit.text(phaseLabel(phase), 64, 532, TacticalUiKit.FONT_VIDEO_BODY,
                    phase == LoadingScreenState.Phase.FAILED ? TacticalUiKit.DANGER : 0xCCD3E0DA);

            if (!this.state.address().isBlank()) {
                kit.text(this.state.address().toUpperCase(Locale.ROOT) + "  //  "
                                + this.state.players() + " PLAYERS",
                        64, 552, TacticalUiKit.FONT_VIDEO_BODY, 0x99C6D3CC);
            }

            drawRoundLoader(kit, phase);
            kit.textRight("PREPARING THE ARENA  //  B4C TAXTIXLEMC", 1232, 682,
                    TacticalUiKit.FONT_VIDEO_BODY, 0x88B6C4BE);
        }
    }

    /**
     * Circular round loader: twelve ticks with a three-tick bright trail. The
     * elapsed clock comes from {@link LoadingScreenState#elapsedMillis()}, so the
     * animation continues while chunks arrive without owning a tick loop.
     */
    private void drawRoundLoader(TacticalUiKit kit, LoadingScreenState.Phase phase) {
        long elapsed = this.state.elapsedMillis();
        int head = (int) ((elapsed / 90L) % LOADER_SEGMENTS);
        for (int index = 0; index < LOADER_SEGMENTS; index++) {
            double angle = -Math.PI / 2.0D + index * (Math.PI * 2.0D / LOADER_SEGMENTS);
            float x = LOADER_X + (float) Math.cos(angle) * LOADER_RADIUS;
            float y = LOADER_Y + (float) Math.sin(angle) * LOADER_RADIUS;
            int distance = Math.floorMod(head - index, LOADER_SEGMENTS);
            int colour;
            float size;
            if (distance == 0) {
                colour = 0xFFEAFBF4;
                size = 7.0F;
            } else if (distance <= 4) {
                colour = TacticalUiKit.withAlpha(0xFFBDEBDF, 1.0F - distance * 0.18F);
                size = 5.0F;
            } else {
                colour = 0x55758B82;
                size = 3.5F;
            }
            kit.rule(x - size / 2.0F, y - size / 2.0F, size, size, colour);
        }
        kit.rule(LOADER_X - 2.0F, LOADER_Y - 2.0F, 4.0F, 4.0F, 0xFFEAFBF4);

        float progress = phase == LoadingScreenState.Phase.CONNECTING
                ? (float) this.state.sweep() : this.state.progress();
        kit.text("ROUND LOADING", 136, 612, TacticalUiKit.FONT_VIDEO_TITLE, TacticalUiKit.TEXT);
        kit.text(phase == LoadingScreenState.Phase.CONNECTING
                        ? "CONTACTING THE MATCH SERVER" : "STREAMING THE ARENA",
                136, 638, TacticalUiKit.FONT_VIDEO_BODY, 0xCCD3E0DA);
        kit.text(Math.round(progress * 100.0F) + "%", 136, 658,
                TacticalUiKit.FONT_VIDEO_SECTION, 0xCCEAFBF4);
        kit.rule(136, 682, 350, 2, 0x66758B82);
        kit.rule(136, 682, Math.max(2.0F, 350.0F * progress), 2, 0xFFBDEBDF);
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
