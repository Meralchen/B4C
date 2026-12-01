package com.fpscraft.client.screen;

import com.fpscraft.util.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * The MULTIPLAYER menu from the footage: a large pixel title, a full-width tab
 * band, an oversized level badge with the XP bar running to the screen edge, a
 * column of bevelled mode buttons (Quick Match carries the map thumbnail), the
 * daily challenges panel and the new-map card, with Back / Options bottom left.
 *
 * The backdrop and both thumbnails are cut from the reference frames by
 * tools/make_ui_textures.py rather than drawn here.
 */
public class FpsMainMenuScreen extends Screen {
    private static final float W = 1280f;
    private static final float H = 720f;
    private static final String[] TABS = {"PLAY", "WEAPONS", "CAREER", "STORE"};
    private static final String[] MODES = {"Quick Match", "Deathmatch", "Competitive", "Practice Range",
            "Custom Game"};
    private static final String[] CHALLENGES = {"Get 25 eliminations", "Get 5 pistol eliminations",
            "Win 3 public games"};
    private static final String[] PROGRESS = {"0/25", "0/5", "0/3"};

    private static final Identifier BACKDROP = new Identifier("fpscraft", "textures/gui/lobby_bg.png");
    private static final Identifier QUICK_MATCH = new Identifier("fpscraft", "textures/gui/quickmatch.png");
    private static final Identifier NEW_MAP = new Identifier("fpscraft", "textures/gui/subway.png");

    // Geometry measured off the 1080p footage and scaled to a 1280x720 basis.
    private static final int LEFT = 67;
    private static final int COL_W = 330;
    private static final int CARD_Y = 203;
    private static final int CARD_H = 110;
    private static final int BTN_TOP = 331;
    private static final int BTN_H = 59;
    private static final int BTN_STEP = 77;
    private static final int RIGHT = 900;
    private static final int RIGHT_W = 330;
    private static final int NEW_MAP_Y = 450;
    private static final int NEW_MAP_W = 333;
    private static final int NEW_MAP_H = 177;

    private float scale = 1f;
    private float ox;
    private float oy;
    private int tab;
    private String status = "";
    private int statusTicks;

    public FpsMainMenuScreen() {
        super(Text.literal("FPS Craft"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        scale = Math.min(sw / W, sh / H);
        ox = (sw - W * scale) / 2f;
        oy = (sh - H * scale) / 2f;

        ctx.fill(0, 0, sw, sh, 0xFF05070A);
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(ox, oy, 0);
        m.scale(scale, scale, 1f);

        ctx.drawTexture(BACKDROP, 0, 0, (int) W, (int) H, 0, 0, (int) W, (int) H, (int) W, (int) H);

        // title, then the full-width tab band the footage has behind the tabs
        drawScaled(ctx, "MULTIPLAYER", LEFT - 5, 30, Palette.WHITE, 4.4f);
        ctx.fill(0, 96, (int) W, 148, 0x4D9AA5AF);
        ctx.fill(0, 96, (int) W, 98, 0x66C8D0D8);
        float tx = LEFT + 23;
        for (int i = 0; i < TABS.length; i++) {
            boolean on = i == tab;
            float tw = textRenderer.getWidth(TABS[i]) * 2.2f + 44;
            if (on) {
                ctx.fill((int) tx - 14, 100, (int) (tx + tw), 144, 0x33FFFFFF);
            }
            drawScaled(ctx, TABS[i], tx, 110, on ? Palette.WHITE : 0xFF9DA3AA, 2.2f);
            tx += tw + 46;
        }

        levelBadge(ctx, mc);

        // mode column: the Quick Match card is the footage's own artwork
        for (int i = 0; i < MODES.length; i++) {
            if (i == 0) {
                quickMatchCard(ctx, in(mouseX, mouseY, LEFT, CARD_Y, COL_W, CARD_H));
                continue;
            }
            int y = BTN_TOP + (i - 1) * BTN_STEP;
            boolean hover = in(mouseX, mouseY, LEFT, y, COL_W, BTN_H);
            bevel(ctx, LEFT, y, COL_W, BTN_H, hover ? 0xFF4A5057 : 0xFF3C4045);
            drawScaled(ctx, MODES[i], LEFT + 12, y + 18, Palette.WHITE, 2.2f);
        }

        challenges(ctx);
        newMapCard(ctx);
        footer(ctx);

        if (statusTicks > 0) {
            statusTicks--;
            drawScaled(ctx, status, LEFT, 640, Palette.YELLOW, 1.4f);
        }

        m.pop();
    }

    /** Quick Match: the card art straight from the footage, caption included. */
    private void quickMatchCard(DrawContext ctx, boolean hover) {
        art(ctx, QUICK_MATCH, LEFT, CARD_Y, COL_W, CARD_H, 495, 165);
        if (hover) {
            ctx.fill(LEFT, CARD_Y, LEFT + COL_W, CARD_Y + CARD_H, 0x1AFFFFFF);
        }
    }

    private void levelBadge(DrawContext ctx, MinecraftClient mc) {
        String name = mc.player == null ? "PROFESSORBIGGY" : mc.player.getGameProfile().getName().toUpperCase();
        drawScaled(ctx, "1", 1104, 24, Palette.WHITE, 3.2f);
        drawScaled(ctx, name, 1128, 36, Palette.WHITE, 1.3f);
        ctx.fill(1128, 52, 1258, 56, 0xFF2A2E33);
        ctx.fill(1128, 52, 1150, 56, 0xFF7FB4E8);
        ctx.fill(1258, 24, 1274, 62, 0xFF3C6FA8);
    }

    private void challenges(DrawContext ctx) {
        int y = 207;
        int h = 206;
        ctx.fill(RIGHT, y, RIGHT + RIGHT_W, y + h, 0xE6101317);
        ctx.fill(RIGHT, y, RIGHT + RIGHT_W, y + 2, 0x33FFFFFF);
        drawScaled(ctx, "Daily Challenges", RIGHT + 16, y + 14, Palette.WHITE, 1.9f);
        for (int i = 0; i < CHALLENGES.length; i++) {
            int ry = y + 55 + i * 45;
            drawScaled(ctx, CHALLENGES[i], RIGHT + 16, ry, 0xFFD7DBDF, 1.25f);
            drawScaled(ctx, PROGRESS[i], RIGHT + RIGHT_W - 52, ry, 0xFF8E959C, 1.1f);
            ctx.fill(RIGHT + 16, ry + 16, RIGHT + RIGHT_W - 16, ry + 20, 0xFF2B3035);
            ctx.fill(RIGHT + 16, ry + 16, RIGHT + 16 + 26, ry + 20, 0xFF8FBF6A);
        }
    }

    /** New map: the Subway card from the footage, caption and map dots included. */
    private void newMapCard(DrawContext ctx) {
        art(ctx, NEW_MAP, RIGHT, NEW_MAP_Y, NEW_MAP_W, NEW_MAP_H, 500, 265);
    }

    private void footer(DrawContext ctx) {
        bevel(ctx, LEFT, 688, 84, 26, 0xFF3C4045);
        drawScaled(ctx, "Back", LEFT + 16, 696, Palette.WHITE, 1.2f);
        bevel(ctx, LEFT + 96, 688, 110, 26, 0xFF3C4045);
        drawScaled(ctx, "Options", LEFT + 140, 696, Palette.WHITE, 1.2f);
        drawScaled(ctx, "fpscraft 1.0.0  ·  fabric 1.20.1", 1010, 700, 0xFF5C6167, 1.0f);
    }

    /** Draws a texture's own pixels into a rectangle of the 1280x720 basis. */
    private void art(DrawContext ctx, Identifier id, int x, int y, int w, int h, int texW, int texH) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(w / (float) texW, h / (float) texH, 1f);
        ctx.drawTexture(id, 0, 0, texW, texH, 0, 0, texW, texH, texW, texH);
        m.pop();
    }

    /** The footage's buttons are chunky: light top/left edge, dark bottom/right. */
    private void bevel(DrawContext ctx, int x, int y, int w, int h, int body) {
        ctx.fill(x, y, x + w, y + h, body);
        ctx.fill(x, y, x + w, y + 3, 0xFF8B9298);
        ctx.fill(x, y, x + 3, y + h, 0xFF767D83);
        ctx.fill(x, y + h - 3, x + w, y + h, 0xFF23272B);
        ctx.fill(x + w - 3, y, x + w, y + h, 0xFF2E3339);
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx > x && mx < x + w && my > y && my < y + h;
    }

    private void draw(DrawContext ctx, String s, float x, float y, int color) {
        ctx.drawText(textRenderer, s, Math.round(x), Math.round(y), color, true);
    }

    private void drawScaled(DrawContext ctx, String s, float x, float y, int color, float sc) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(sc, sc, 1f);
        ctx.drawText(textRenderer, s, 0, 0, color, true);
        m.pop();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float sx = (float) ((mouseX - ox) / scale);
        float sy = (float) ((mouseY - oy) / scale);
        float tx = LEFT + 23;
        for (int i = 0; i < TABS.length; i++) {
            float tw = textRenderer.getWidth(TABS[i]) * 2.2f + 44;
            if (sx >= tx - 14 && sx <= tx + tw && sy >= 100 && sy <= 144) {
                tab = i;
                return true;
            }
            tx += tw + 46;
        }
        if (sx >= LEFT && sx <= LEFT + COL_W && sy >= CARD_Y && sy <= CARD_Y + CARD_H) {
            quickMatch();
            return true;
        }
        for (int i = 1; i < MODES.length; i++) {
            int y = BTN_TOP + (i - 1) * BTN_STEP;
            if (sx >= LEFT && sx <= LEFT + COL_W && sy >= y && sy <= y + BTN_H) {
                status = MODES[i] + " is not part of this build.";
                statusTicks = 100;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void quickMatch() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String target = System.getProperty("fpscraft.serverAddress", "127.0.0.1:25565");
        ServerAddress address = ServerAddress.parse(target);
        ServerInfo info = new ServerInfo("FPS Craft", target, false);
        ConnectScreen.connect(this, mc, address, info, false);
    }
}
