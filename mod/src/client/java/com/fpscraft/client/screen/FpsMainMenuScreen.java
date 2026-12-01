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

/**
 * The MULTIPLAYER menu from the footage: a large pixel title, a full-width tab
 * band, an oversized level badge with the XP bar running to the screen edge, a
 * column of bevelled mode buttons (Quick Match carries the map thumbnail), the
 * daily challenges panel and the new-map card, with Back / Options bottom left.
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

    // Geometry measured off the 1080p footage and scaled to a 1280x720 basis.
    private static final int LEFT = 64;
    private static final int COL_W = 344;
    private static final int BTN_TOP = 200;
    private static final int BTN_H = 52;
    private static final int BTN_STEP = 64;
    private static final int RIGHT = 897;
    private static final int RIGHT_W = 330;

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

        backdrop(ctx);

        // title, then the full-width tab band the footage has behind the tabs
        drawScaled(ctx, "MULTIPLAYER", 62, 30, Palette.WHITE, 4.4f);
        ctx.fill(0, 96, (int) W, 148, 0x4D9AA5AF);
        ctx.fill(0, 96, (int) W, 98, 0x66C8D0D8);
        float tx = 90;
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

        // mode column
        for (int i = 0; i < MODES.length; i++) {
            int y = BTN_TOP + i * BTN_STEP;
            boolean hover = i <= 0 && in(mouseX, mouseY, LEFT, y, COL_W, BTN_H);
            if (i == 0) {
                quickMatchCard(ctx, y, hover);
                continue;
            }
            bevel(ctx, LEFT, y, COL_W, BTN_H, hover ? 0xFF4A5057 : 0xFF3C4045);
            drawScaled(ctx, MODES[i], LEFT + 18, y + 14, Palette.WHITE, 2.2f);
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

    /** Soft, blurred-looking chalet backdrop: bands plus a vignette, no hard edges. */
    private void backdrop(DrawContext ctx) {
        ctx.fill(0, 0, (int) W, (int) H, 0xFF1A2129);
        for (int i = 0; i < 26; i++) {
            int y = i * 28;
            int shade = 0x0E + (i * 3) % 26;
            ctx.fill(0, y, (int) W, y + 28, (shade << 24) | 0x101820);
        }
        for (int i = 0; i < 9; i++) {
            int x = 40 + i * 150;
            int h = 150 + (i * 71) % 190;
            ctx.fill(x, 330 - h, x + 190, 330, 0x16202A30);
        }
        ctx.fill(0, 326, (int) W, 334, 0x33586A78);
        ctx.fill(0, 0, (int) W, 92, 0x66101519);
        // vignette
        for (int i = 0; i < 8; i++) {
            ctx.fill(i * 6, 0, i * 6 + 6, (int) H, 0x33000000);
            ctx.fill((int) W - i * 6 - 6, 0, (int) W - i * 6, (int) H, 0x33000000);
            ctx.fill(0, i * 6, (int) W, i * 6 + 6, 0x26000000);
            ctx.fill(0, (int) H - i * 6 - 6, (int) W, (int) H - i * 6, 0x3A000000);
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

    /** Quick Match: a bevelled row whose right half is the map thumbnail. */
    private void quickMatchCard(DrawContext ctx, int y, boolean hover) {
        int thumbW = 176;
        bevel(ctx, LEFT, y, COL_W - thumbW, BTN_H + 8, hover ? 0xFF4A5057 : 0xFF3C4045);
        drawScaled(ctx, "Quick Match", LEFT + 18, y + 18, Palette.WHITE, 2.2f);
        int x = LEFT + COL_W - thumbW;
        ctx.fill(x, y, x + thumbW, y + BTN_H + 8, 0xFF243447);
        // brick wall
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 7; col++) {
                int bx = x + 4 + col * 24 + (row % 2) * 12;
                int by = y + 4 + row * 11;
                ctx.fill(bx, by, Math.min(bx + 22, x + thumbW - 2), by + 9, 0xFF6B4A3C);
            }
        }
        // operator with a rifle silhouette
        ctx.fill(x + 96, y + 14, x + 112, y + 28, 0xFF2B1D16);
        ctx.fill(x + 92, y + 28, x + 118, y + 46, 0xFF3E5C3A);
        ctx.fill(x + 60, y + 32, x + 104, y + 37, 0xFF15171A);
        ctx.fill(x + 104, y + 29, x + 110, y + 40, 0xFF15171A);
        ctx.fill(0, 0, 0, 0, 0);
        ctx.fill(x, y + BTN_H + 8 - 2, x + thumbW, y + BTN_H + 8, 0x55000000);
    }

    private void challenges(DrawContext ctx) {
        int y = 200;
        int h = 196;
        ctx.fill(RIGHT, y, RIGHT + RIGHT_W, y + h, 0xE6101317);
        ctx.fill(RIGHT, y, RIGHT + RIGHT_W, y + 2, 0x33FFFFFF);
        drawScaled(ctx, "Daily Challenges", RIGHT + 16, y + 14, Palette.WHITE, 1.9f);
        for (int i = 0; i < CHALLENGES.length; i++) {
            int ry = y + 52 + i * 44;
            drawScaled(ctx, CHALLENGES[i], RIGHT + 16, ry, 0xFFD7DBDF, 1.25f);
            drawScaled(ctx, PROGRESS[i], RIGHT + RIGHT_W - 52, ry, 0xFF8E959C, 1.1f);
            ctx.fill(RIGHT + 16, ry + 16, RIGHT + RIGHT_W - 16, ry + 20, 0xFF2B3035);
            ctx.fill(RIGHT + 16, ry + 16, RIGHT + 16 + 26, ry + 20, 0xFF8FBF6A);
        }
    }

    private void newMapCard(DrawContext ctx) {
        int y = 416;
        int h = 188;
        ctx.fill(RIGHT, y, RIGHT + RIGHT_W, y + h, 0xE6101317);
        // subway art
        int ix = RIGHT + 10;
        int iy = y + 10;
        int iw = RIGHT_W - 20;
        int ih = h - 20;
        ctx.fill(ix, iy, ix + iw, iy + ih, 0xFF2A2F36);
        ctx.fill(ix, iy + ih / 2, ix + iw, iy + ih, 0xFF3A4048);
        for (int c = 0; c < 6; c++) {
            int cx = ix + 8 + c * 52;
            ctx.fill(cx, iy + 18, cx + 40, iy + ih / 2 - 6, 0xFF5B6169);
        }
        ctx.fill(ix + iw / 2 - 26, iy + ih / 2, ix + iw / 2 + 26, iy + ih, 0xFFC9B36A);
        drawScaled(ctx, "New Map: Subway", ix + 8, iy + ih - 26, Palette.WHITE, 1.9f);
    }

    private void footer(DrawContext ctx) {
        bevel(ctx, LEFT, 660, 84, 26, 0xFF3C4045);
        drawScaled(ctx, "Back", LEFT + 16, 668, Palette.WHITE, 1.2f);
        bevel(ctx, LEFT + 96, 660, 110, 26, 0xFF3C4045);
        drawScaled(ctx, "Options", LEFT + 140, 668, Palette.WHITE, 1.2f);
        drawScaled(ctx, "fpscraft 1.0.0  ·  fabric 1.20.1", 1010, 690, 0xFF5C6167, 1.0f);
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
        float tx = 90;
        for (int i = 0; i < TABS.length; i++) {
            float tw = textRenderer.getWidth(TABS[i]) * 2.2f + 44;
            if (sx >= tx - 14 && sx <= tx + tw && sy >= 100 && sy <= 144) {
                tab = i;
                return true;
            }
            tx += tw + 46;
        }
        for (int i = 0; i < MODES.length; i++) {
            int y = BTN_TOP + i * BTN_STEP;
            if (sx >= LEFT && sx <= LEFT + COL_W && sy >= y && sy <= y + BTN_H + (i == 0 ? 8 : 0)) {
                if (i == 0) {
                    quickMatch();
                } else {
                    status = MODES[i] + " is not part of this build.";
                    statusTicks = 100;
                }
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
