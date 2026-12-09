package com.tacticalmc.ui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;

/**
 * The one drawing kit every B4C TaxtixleMC screen and HUD uses. Nothing here
 * touches vanilla widgets: everything is {@link DrawContext} primitives plus
 * the vanilla bitmap font, so a panel, a button or a scoreboard row looks the
 * same on the title screen, in the lobby and during a match.
 *
 * <h2>Virtual canvas</h2>
 * All widget coordinates are given on the 1280x720 design canvas from
 * {@code docs/04-HUD-AND-UI-SPEC.md}. {@link #begin} maps that canvas onto the
 * real window with {@code scale = min(width / 1280, height / 720)}, centred, so
 * an anchor written as {@code x / 1280} stays a fixed fraction of the frame at
 * every resolution. At 1280x720 with GUI scale 1 the mapping is 1:1.
 *
 * <pre>{@code
 * try (TacticalUiKit kit = TacticalUiKit.begin(context, width, height)) {
 *     kit.dim(TacticalUiKit.DIM_QUEUE);
 *     kit.panel(new TacticalUiKit.Rect(320, 150, 640, 330));
 *     kit.textCentered("SEARCHING FOR MATCH", 640, 242, TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);
 * }
 * }</pre>
 *
 * <p>An instance is valid for one frame: {@link #begin} pushes the canvas
 * transform and {@link #end} (or {@code close}) pops it. Using a kit after
 * {@code end} throws rather than drawing into the next frame's matrix.
 */
@Environment(EnvType.CLIENT)
public final class TacticalUiKit implements AutoCloseable {
    /** Design canvas width, see the HUD spec. */
    public static final int CANVAS_WIDTH = 1280;
    /** Design canvas height, see the HUD spec. */
    public static final int CANVAS_HEIGHT = 720;

    /** Body labels, kill feed and table rows: the original panel UI scale. */
    public static final float FONT_BODY = 1.15F;
    /** Section labels and the ammo reserve: the original panel UI scale. */
    public static final float FONT_SECTION = 1.35F;
    /** Panel titles and team names: the original panel UI scale. */
    public static final float FONT_TITLE = 1.75F;
    /** Big numbers: queue count, score: the original panel UI scale. */
    public static final float FONT_NUMBER = 2.8F;
    /** Screen titles: MATCH FOUND, ROUND WON: the original panel UI scale. */
    public static final float FONT_DISPLAY = 4.2F;

    /** Video UI body labels, sized for the full-bleed reference treatment. */
    public static final float FONT_VIDEO_BODY = 1.5F;
    /** Video UI section labels. */
    public static final float FONT_VIDEO_SECTION = 1.85F;
    /** Video UI panel titles and team names. */
    public static final float FONT_VIDEO_TITLE = 2.35F;
    /** Video UI big numbers: scores and the round clock. */
    public static final float FONT_VIDEO_NUMBER = 3.6F;
    /** Video UI screen titles: LOADOUT, MATCH FOUND. */
    public static final float FONT_VIDEO_DISPLAY = 5.8F;

    /** Frame behind a menu screen; translucent so the map stays visible. */
    public static final int BACKDROP = 0xD80A0C10;
    /** Panel fill: warm charcoal like the video's menu bars. */
    public static final int SURFACE = 0xF0181B1F;
    /** Panel fill for raised elements such as buttons. */
    public static final int SURFACE_RAISED = 0xFF252A30;
    /** Panel outline. */
    public static final int BORDER = 0xFF4B535C;
    /** Bar track and other empty areas. */
    public static final int TRACK = 0xFF30363D;
    /** The tactical blue accent: rules, bars, focus. */
    public static final int ACCENT = 0xFF2FA8FF;
    /** The reference menu's cyan: MATCH FOUND, progress bars, active tabs. */
    public static final int VIDEO_BLUE = 0xFF35B4F2;
    /** Accent at 25 % for selected rows. */
    public static final int ACCENT_WASH = 0x502FA8FF;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_MUTED = 0xFFC2C8CE;
    public static final int TEXT_DIM = 0xFF858E97;
    public static final int SUCCESS = 0xFF67D98A;
    public static final int WARNING = 0xFFFFC14D;
    public static final int DANGER = 0xFFFF5A5A;
    /** Attacking side, blue per the game spec, matching {@code Team.ALPHA}. */
    public static final int ATTACKERS = 0xFF3EA6FF;
    /** Defending side, red per the game spec, matching {@code Team.BRAVO}. */
    public static final int DEFENDERS = 0xFFE04B4B;

    /** The supplied shield mark, shipped in the mod's own assets at 128x128. */
    private static final net.minecraft.util.Identifier LOGO =
            new net.minecraft.util.Identifier("tacticalmc", "textures/ui/logo.png");

    /** Queue dim layer, {@code #B0000000}. */
    public static final int DIM_QUEUE = 0xB0000000;
    /** Match-found dim layer, {@code #E8101010}. */
    public static final int DIM_MATCH_FOUND = 0xE8101010;
    /** TAB scoreboard dim layer, {@code #C0000000}. */
    public static final int DIM_SCOREBOARD = 0xC0000000;
    /** Round-end dim layer, {@code #66000000}, keeps the HUD readable. */

    /** The rule along the top edge of a panel. */
    public static final float PANEL_RULE = 3.0F;

    /** Canvas to window mapping for one frame. */
    public record Canvas(float scale, float offsetX, float offsetY, int screenWidth, int screenHeight) {
        /**
         * Fits the 1280x720 canvas into the window and centres it. A window
         * without a drawable size falls back to 1:1 so callers never get a
         * degenerate scale.
         */
        public static Canvas fit(int screenWidth, int screenHeight) {
            if (screenWidth <= 0 || screenHeight <= 0) {
                return new Canvas(1.0F, 0.0F, 0.0F, CANVAS_WIDTH, CANVAS_HEIGHT);
            }
            float scale = Math.min(screenWidth / (float) CANVAS_WIDTH, screenHeight / (float) CANVAS_HEIGHT);
            return new Canvas(
                    scale,
                    (screenWidth - CANVAS_WIDTH * scale) / 2.0F,
                    (screenHeight - CANVAS_HEIGHT * scale) / 2.0F,
                    screenWidth,
                    screenHeight);
        }

        /** Canvas x to window x. */
        public float toScreenX(float canvasX) {
            return this.offsetX + canvasX * this.scale;
        }

        /** Canvas y to window y. */
        public float toScreenY(float canvasY) {
            return this.offsetY + canvasY * this.scale;
        }
    }

    /** A rectangle on the design canvas. */
    public record Rect(float x, float y, float width, float height) {
        public float right() {
            return this.x + this.width;
        }

        public float bottom() {
            return this.y + this.height;
        }

        public float centerX() {
            return this.x + this.width / 2.0F;
        }

        public float centerY() {
            return this.y + this.height / 2.0F;
        }

        /** True when a mouse position (window coordinates) is inside. */
        public boolean contains(Canvas canvas, double mouseX, double mouseY) {
            float localX = (float) ((mouseX - canvas.offsetX()) / canvas.scale());
            float localY = (float) ((mouseY - canvas.offsetY()) / canvas.scale());
            return localX >= this.x && localX < right() && localY >= this.y && localY < bottom();
        }

        /** Same rect shrunk by {@code amount} on every side. */
        public Rect inset(float amount) {
            return new Rect(this.x + amount, this.y + amount,
                    Math.max(0.0F, this.width - amount * 2.0F), Math.max(0.0F, this.height - amount * 2.0F));
        }
    }

    /** How a {@link #button} is currently treated by the pointer. */
    public enum ButtonState {
        NORMAL,
        HOVERED,
        DISABLED
    }

    private final DrawContext context;
    private final TextRenderer textRenderer;
    private final Canvas canvas;
    private final MatrixStack matrices;
    private int clipDepth;
    private boolean finished;

    private TacticalUiKit(DrawContext context, TextRenderer textRenderer, Canvas canvas) {
        this.context = context;
        this.textRenderer = textRenderer;
        this.canvas = canvas;
        this.matrices = context.getMatrices();
    }

    /**
     * Starts a frame on the 1280x720 canvas and returns the kit for it. Draw
     * with the result and close it (try-with-resources) before anything else
     * draws.
     */
    public static TacticalUiKit begin(DrawContext context, int screenWidth, int screenHeight) {
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer renderer = client == null ? null : client.textRenderer;
        return begin(context, renderer, screenWidth, screenHeight);
    }

    /** Same as {@link #begin(DrawContext, int, int)} with an explicit font. */
    public static TacticalUiKit begin(
            DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight) {
        if (context == null) {
            throw new IllegalArgumentException("context is required");
        }
        if (textRenderer == null) {
            throw new IllegalArgumentException("textRenderer is required (is the client initialized?)");
        }
        Canvas canvas = Canvas.fit(screenWidth, screenHeight);
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        matrices.translate(canvas.offsetX(), canvas.offsetY(), 0.0);
        matrices.scale(canvas.scale(), canvas.scale(), 1.0F);
        return new TacticalUiKit(context, textRenderer, canvas);
    }

    public Canvas canvas() {
        return this.canvas;
    }

    public DrawContext context() {
        return this.context;
    }

    public TextRenderer textRenderer() {
        return this.textRenderer;
    }

    /** Pops the canvas transform. Idempotent. */
    /** Draws the B4C shield mark from the mod's icon texture. */
    public void logo(float x, float y, float size) {
        ensureActive();
        int px = Math.round(x);
        int py = Math.round(y);
        int edge = Math.round(size);
        // 128x128 source; the last two arguments keep the square aspect.
        this.context.drawTexture(LOGO, px, py, 0, 0, edge, edge, 128, 128);
    }

    /**
     * Draws a texture stretched into {@code rect}. The source image covers the
     * whole quad at every resolution; menu/background art uses this rather than
     * an atlas crop.
     */
    public void image(net.minecraft.util.Identifier texture, Rect rect) {
        ensureActive();
        int px = Math.round(rect.x());
        int py = Math.round(rect.y());
        int width = Math.round(rect.width());
        int height = Math.round(rect.height());
        if (width <= 0 || height <= 0) {
            return;
        }
        this.context.drawTexture(texture, px, py, 0.0F, 0.0F, width, height, width, height);
    }

    /** One sprite out of a texture atlas, e.g. a vanilla heart icon. */
    public void sprite(net.minecraft.util.Identifier texture, Rect rect,
                       int u, int v, int spriteWidth, int spriteHeight) {
        ensureActive();
        this.context.drawTexture(texture, Math.round(rect.x()), Math.round(rect.y()),
                u, v, Math.round(rect.width()), Math.round(rect.height()), spriteWidth, spriteHeight);
    }

    /** A texture in the mod namespace, e.g. {@code textures/ui/loading_forest.jpg}. */
    public static net.minecraft.util.Identifier asset(String path) {
        return new net.minecraft.util.Identifier("tacticalmc", path);
    }

    /** Four short bright ticks on the corners of a panel. */
    public void cornerTicks(Rect rect, float length, int color) {
        ensureActive();
        fill(rect.x(), rect.y(), length, 2.0F, color);
        fill(rect.x(), rect.y(), 2.0F, length, color);
        fill(rect.right() - length, rect.y(), length, 2.0F, color);
        fill(rect.right() - 2.0F, rect.y(), 2.0F, length, color);
        fill(rect.x(), rect.bottom() - 2.0F, length, 2.0F, color);
        fill(rect.x(), rect.bottom() - length, 2.0F, length, color);
        fill(rect.right() - length, rect.bottom() - 2.0F, length, 2.0F, color);
        fill(rect.right() - 2.0F, rect.bottom() - length, 2.0F, length, color);
    }

    @Override
    public void close() {
        if (this.finished) {
            return;
        }
        while (this.clipDepth > 0) {
            this.context.disableScissor();
            this.clipDepth--;
        }
        this.matrices.pop();
        this.finished = true;
    }

    // --------------------------------------------------------------- surfaces

    /** Fills the whole window, including any letterbox bars, with {@code argb}. */
    public void dim(int argb) {
        ensureActive();
        float left = -this.canvas.offsetX() / this.canvas.scale();
        float top = -this.canvas.offsetY() / this.canvas.scale();
        float right = left + this.canvas.screenWidth() / this.canvas.scale();
        float bottom = top + this.canvas.screenHeight() / this.canvas.scale();
        fill(left, top, right - left, bottom - top, argb);
    }

    /** A surface panel with a border and the 4 px accent rule along the top. */
    public void panel(Rect rect) {
        panel(rect, SURFACE, BORDER, ACCENT);
    }

    /** A surface panel; a {@code ruleColor} of 0 skips the top rule. */
    public void panel(Rect rect, int fill, int border, int ruleColor) {
        ensureActive();
        fill(rect.x(), rect.y(), rect.width(), rect.height(), fill);
        outline(rect, border);
        if (ruleColor != 0) {
            fill(rect.x(), rect.y(), rect.width(), PANEL_RULE, ruleColor);
        }
    }

    /** A horizontal rule of {@code thickness} canvas pixels. */
    public void rule(float x, float y, float width, float thickness, int color) {
        ensureActive();
        fill(x, y, width, thickness, color);
    }

    /** A one pixel hairline divider. */
    public void divider(float x, float y, float width) {
        rule(x, y, width, 1.0F, 0x1AFFFFFF);
    }

    /** A table or loadout row; {@code highlighted} marks the local player. */
    public void row(Rect rect, boolean highlighted) {
        ensureActive();
        fill(rect.x(), rect.y(), rect.width(), rect.height(), highlighted ? ACCENT_WASH : 0x24101419);
        rule(rect.x(), rect.bottom() - 1.0F, rect.width(), 1.0F, 0x14FFFFFF);
    }

    /** The top-left objective chip: accent band, then the label. */
    public void chip(Rect rect, String label, int accent) {
        ensureActive();
        fill(rect.x(), rect.y(), rect.width(), rect.height(), SURFACE_RAISED);
        outline(rect, BORDER);
        fill(rect.x(), rect.y(), 4.0F, rect.height(), accent);
        text(label, rect.x() + 14.0F,
                rect.centerY() - textHeight(FONT_SECTION) / 2.0F, FONT_SECTION, accent);
    }

    // ------------------------------------------------------------------ fills

    /** A bar whose filled fraction is {@code progress} in 0..1. */
    public void bar(Rect rect, float progress) {
        bar(rect, progress, TRACK, ACCENT);
    }

    public void bar(Rect rect, float progress, int trackColor, int fillColor) {
        ensureActive();
        fill(rect.x(), rect.y(), rect.width(), rect.height(), trackColor);
        float amount = clamp01(progress);
        if (amount > 0.0F) {
            fill(rect.x(), rect.y(), Math.max(1.0F, rect.width() * amount), rect.height(), fillColor);
        }
    }

    // ------------------------------------------------------------------- text

    /** Left aligned text with the hard vanilla shadow, scaled from the canvas. */
    public void text(String value, float x, float y, float scale, int color) {
        ensureActive();
        if (value == null || value.isEmpty()) {
            return;
        }
        float local = localTextScale(scale);
        this.matrices.push();
        this.matrices.translate(x, y, 0.0);
        this.matrices.scale(local, local, 1.0F);
        this.context.drawTextWithShadow(this.textRenderer, value, 0, 0, color);
        this.matrices.pop();
    }

    /**
     * The font scale in canvas units, snapped to quarter-pixel steps once the
     * text lands under one on-screen pixel per font pixel. At 1280x720 and up
     * this is the caller's scale unchanged; on a small window it is the value
     * that keeps a glyph on whole screen pixels instead of smearing it across
     * fractions of one, which is the font bug small windows used to show.
     */
    private float localTextScale(float scale) {
        float canvasScale = this.canvas.scale();
        float screenScale = canvasScale * scale;
        if (canvasScale <= 0.0F || screenScale >= 1.0F) {
            return scale;
        }
        float snapped = Math.min(1.0F, Math.max(0.5F, Math.round(screenScale * 4.0F) / 4.0F));
        return snapped / canvasScale;
    }

    /** Text centred on {@code centerX}. */
    public void textCentered(String value, float centerX, float y, float scale, int color) {
        text(value, centerX - textWidth(value, scale) / 2.0F, y, scale, color);
    }

    /** Text whose right edge lands on {@code rightX}. */
    public void textRight(String value, float rightX, float y, float scale, int color) {
        text(value, rightX - textWidth(value, scale), y, scale, color);
    }

    /** Width of {@code value} at {@code scale} in canvas pixels. */
    public int textWidth(String value, float scale) {
        if (value == null || value.isEmpty()) {
            return 0;
        }
        return Math.round(this.textRenderer.getWidth(value) * localTextScale(scale));
    }

    /** Height of one line at {@code scale} in canvas pixels. */
    public float textHeight(float scale) {
        return this.textRenderer.fontHeight * localTextScale(scale);
    }

    // ---------------------------------------------------------------- buttons

    /** A flat text button drawn by the kit, never a {@code ButtonWidget}. */
    public void button(Rect rect, String label, ButtonState state) {
        button(rect, label, state, ACCENT);
    }

    public void button(Rect rect, String label, ButtonState state, int accent) {
        ensureActive();
        int fill = switch (state) {
            case NORMAL -> SURFACE_RAISED;
            case HOVERED -> mix(SURFACE_RAISED, accent, 0.32F);
            case DISABLED -> 0xFF121821;
        };
        int border = state == ButtonState.DISABLED ? BORDER : accent;
        int labelColor = state == ButtonState.DISABLED ? TEXT_DIM : TEXT;
        fill(rect.x(), rect.y(), rect.width(), rect.height(), fill);
        outline(rect, border);
        if (state == ButtonState.HOVERED) {
            fill(rect.x(), rect.y(), 4.0F, rect.height(), accent);
        }
        textCentered(label, rect.centerX(), rect.centerY() - textHeight(FONT_SECTION) / 2.0F,
                FONT_SECTION, labelColor);
    }

    // ------------------------------------------------------------ stone menu

    /**
     * The reference menu's stone button: a grey vertical gradient, a black
     * outer edge, a light bevel along the top and a white label. Every front
     * end screen uses this one shape, so the title screen, the lobby and the
     * pause surfaces read as the same build.
     */
    public void stone(Rect rect, String label, ButtonState state) {
        ensureActive();
        int top = switch (state) {
            case NORMAL -> 0xFF6F6F6F;
            case HOVERED -> 0xFF8FA9B4;
            case DISABLED -> 0xFF3E3E3E;
        };
        int bottom = switch (state) {
            case NORMAL -> 0xFF4C4C4C;
            case HOVERED -> 0xFF6E8B98;
            case DISABLED -> 0xFF333333;
        };
        int x = Math.round(rect.x());
        int y = Math.round(rect.y());
        int right = Math.round(rect.right());
        int floor = Math.round(rect.bottom());
        // Drop shadow, then the footage's 2 px black edge and 1 px bevels.
        this.context.fill(x + 3, y + 3, right + 3, floor + 3, 0x66000000);
        this.context.fill(x, y, right, floor, 0xFF141414);
        this.context.fillGradient(x + 2, y + 2, right - 2, floor - 2, top, bottom);
        fill(rect.x() + 2.0F, rect.y() + 2.0F, rect.width() - 4.0F, 1.0F, 0xC6FFFFFF);
        fill(rect.x() + 2.0F, rect.bottom() - 3.0F, rect.width() - 4.0F, 1.0F, 0x66000000);
        fill(rect.x() + 2.0F, rect.y() + 2.0F, 1.0F, rect.height() - 4.0F, 0x33FFFFFF);
        fill(rect.right() - 3.0F, rect.y() + 2.0F, 1.0F, rect.height() - 4.0F, 0x33000000);
        text(label, rect.x() + 14.0F,
                rect.centerY() - textHeight(FONT_VIDEO_TITLE) / 2.0F + 1.0F,
                FONT_VIDEO_TITLE, state == ButtonState.DISABLED ? 0xFFA0A0A0 : TEXT);
    }

    /** A stone button that carries the selected state with a cyan bar. */
    public void stoneSelected(Rect rect, String label) {
        stone(rect, label, ButtonState.NORMAL);
        ensureActive();
        fill(rect.x() + 2.0F, rect.bottom() - 5.0F, rect.width() - 4.0F, 3.0F, VIDEO_BLUE);
    }

    /** Vertical gradient inside {@code rect}, for menu backdrops. */
    public void gradient(Rect rect, int top, int bottom) {
        ensureActive();
        this.context.fillGradient(Math.round(rect.x()), Math.round(rect.y()),
                Math.round(rect.right()), Math.round(rect.bottom()), top, bottom);
    }

    // ------------------------------------------------------------ hud pieces

    /** Four arms around the crosshair centre; {@code spread} is the gap. */
    public void crosshair(float centerX, float centerY, float spread, int color) {
        crosshair(centerX, centerY, spread, 3.0F, 8.0F, color);
    }

    /** Four arms of {@code thickness} and {@code length}, {@code spread} away from centre. */
    public void crosshair(
            float centerX, float centerY, float spread, float thickness, float length, int color) {
        ensureActive();
        float half = thickness / 2.0F;
        fill(centerX - half, centerY - spread - length, thickness, length, color);
        fill(centerX - half, centerY + spread, thickness, length, color);
        fill(centerX - spread - length, centerY - half, length, thickness, color);
        fill(centerX + spread, centerY - half, length, thickness, color);
    }

    /** Four corner ticks of a hit marker, red for a headshot. */
    public void hitmarker(float centerX, float centerY, float size, int color) {
        markerTick(centerX, centerY, size, 1.0F, 1.0F, color);
        markerTick(centerX, centerY, size, -1.0F, 1.0F, color);
        markerTick(centerX, centerY, size, 1.0F, -1.0F, color);
        markerTick(centerX, centerY, size, -1.0F, -1.0F, color);
    }

    private void markerTick(
            float centerX, float centerY, float size, float directionX, float directionY, int color) {
        float gap = size * 0.35F;
        float arm = size * 0.65F;
        for (float step = 0.0F; step < arm; step += 1.0F) {
            float x = centerX + directionX * (gap + step);
            float y = centerY + directionY * (gap + step);
            fill(x, y, 2.0F, 2.0F, color);
        }
    }

    // ---------------------------------------------------------------- clipping

    /** Clips everything drawn to {@code rect} until {@link #unclip}. */
    public void clip(Rect rect) {
        ensureActive();
        int x1 = Math.round(this.canvas.toScreenX(rect.x()));
        int y1 = Math.round(this.canvas.toScreenY(rect.y()));
        int x2 = Math.round(this.canvas.toScreenX(rect.right()));
        int y2 = Math.round(this.canvas.toScreenY(rect.bottom()));
        this.context.enableScissor(x1, y1, Math.max(x1 + 1, x2), Math.max(y1 + 1, y2));
        this.clipDepth++;
    }

    /** Removes the clip opened by the matching {@link #clip}. */
    public void unclip() {
        ensureActive();
        if (this.clipDepth <= 0) {
            throw new IllegalStateException("unclip without a matching clip");
        }
        this.context.disableScissor();
        this.clipDepth--;
    }

    // ----------------------------------------------------------------- helpers

    /** Replaces the alpha channel of {@code argb}. */
    public static int withAlpha(int argb, float alpha) {
        int value = Math.round(clamp01(alpha) * 255.0F);
        return (value << 24) | (argb & 0x00FFFFFF);
    }

    /** Linear blend from {@code from} to {@code to}, including alpha. */
    public static int mix(int from, int to, float amount) {
        float t = clamp01(amount);
        int a = blend((from >>> 24) & 0xFF, (to >>> 24) & 0xFF, t);
        int r = blend((from >>> 16) & 0xFF, (to >>> 16) & 0xFF, t);
        int g = blend((from >>> 8) & 0xFF, (to >>> 8) & 0xFF, t);
        int b = blend(from & 0xFF, to & 0xFF, t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static int blend(int from, int to, float amount) {
        return Math.round(from + (to - from) * amount);
    }

    private void fill(float x, float y, float width, float height, int color) {
        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.round(x + width);
        int y2 = Math.round(y + height);
        if (x2 <= x1 || y2 <= y1 || (color >>> 24) == 0) {
            return;
        }
        this.context.fill(x1, y1, x2, y2, color);
    }

    private void outline(Rect rect, int color) {
        fill(rect.x(), rect.y(), rect.width(), 1.0F, color);
        fill(rect.x(), rect.bottom() - 1.0F, rect.width(), 1.0F, color);
        fill(rect.x(), rect.y(), 1.0F, rect.height(), color);
        fill(rect.right() - 1.0F, rect.y(), 1.0F, rect.height(), color);
    }

    private void ensureActive() {
        if (this.finished) {
            throw new IllegalStateException("TacticalUiKit used after end()");
        }
    }
}
