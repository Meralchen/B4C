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

/** MULTIPLAYER menu: tabs, badge, quick match column, daily challenges, new map card. */
public class FpsMainMenuScreen extends Screen {
    private static final float W = 1280f;
    private static final float H = 720f;
    private static final String[] TABS = {"PLAY", "WEAPONS", "CAREER", "STORE"};
    private static final String[] MODES = {"Quick Match", "Deathmatch", "Competitive", "Practice Range", "Custom Game"};
    private static final String[] CHALLENGES = {"Win 3 rounds", "Land 25 headshots", "Extract the hostage",
            "3 kills without dying"};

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

        ctx.fill(0, 0, sw, sh, 0xFF07090C);
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(ox, oy, 0);
        m.scale(scale, scale, 1f);

        // snowy chalet backdrop bands
        ctx.fill(0, 0, (int) W, (int) H, 0xFF0A0D11);
        ctx.fill(0, 420, (int) W, (int) H, 0xFF0E1319);
        for (int i = 0; i < 14; i++) {
            int h = 40 + (i * 37) % 120;
            ctx.fill(i * 96, 420 - h / 2, i * 96 + 84, 420, 0xFF121820);
        }
        ctx.fill(0, 420, (int) W, 424, 0xFF1C2733);

        // title with underline
        drawScaled(ctx, "MULTIPLAYER", 70, 54, Palette.WHITE, 3.0f);
        ctx.fill(70, 100, 70 + 330, 103, Palette.BLUE);
        draw(ctx, "FPS CRAFT  ·  6v6 HOSTAGE RESCUE", 70, 112, Palette.withAlpha(0xFFFFFF, 160));

        // tabs
        int tx = 70;
        for (int i = 0; i < TABS.length; i++) {
            int tw = textRenderer.getWidth(TABS[i]) + 30;
            boolean on = i == tab;
            ctx.fill(tx, 140, tx + tw, 170, on ? Palette.panel(220) : 0x66101010);
            if (on) ctx.fill(tx, 167, tx + tw, 170, Palette.BLUE);
            draw(ctx, TABS[i], tx + 15, 151, on ? Palette.WHITE : 0xFF8A8A8A);
            tx += tw + 8;
        }

        // player badge top right
        String name = mc.player == null ? "OPERATOR" : mc.player.getGameProfile().getName().toUpperCase();
        int bw = textRenderer.getWidth(name) + 90;
        ctx.fill(1280 - bw - 60, 54, 1280 - 60, 104, Palette.panel(220));
        ctx.fill(1280 - bw - 60, 54, 1280 - bw - 56, 104, Palette.BLUE);
        draw(ctx, name, 1280 - bw - 44, 68, Palette.WHITE);
        draw(ctx, "LVL 1  ·  0 XP", 1280 - bw - 44, 82, 0xFF8A8A8A);
        ctx.fill(1280 - 56, 54, 1280 - 16, 104, 0xFF2A4A6A);

        // left column modes
        int y = 200;
        for (int i = 0; i < MODES.length; i++) {
            int h = 54;
            boolean hover = mouseX > 70 && mouseX < 470 && mouseY > y && mouseY < y + h;
            ctx.fill(70, y, 470, y + h, hover ? 0xE62A3A4A : Palette.panel(200));
            ctx.fill(70, y, 74, y + h, i == 0 ? Palette.BLUE : 0xFF334455);
            drawScaled(ctx, MODES[i], 90, y + 12, Palette.WHITE, 1.4f);
            draw(ctx, i == 0 ? "6v6 hostage rescue on Chalet" : "coming with the full release",
                    90, y + 32, 0xFF8A8A8A);
            y += h + 10;
        }

        // daily challenges right column
        ctx.fill(760, 200, 1220, 420, Palette.panel(200));
        draw(ctx, "DAILY CHALLENGES", 780, 214, Palette.YELLOW);
        for (int i = 0; i < CHALLENGES.length; i++) {
            int cy = 246 + i * 42;
            draw(ctx, CHALLENGES[i], 780, cy, Palette.WHITE);
            ctx.fill(780, cy + 14, 1200, cy + 20, 0xFF202020);
            int pct = 20 + i * 15;
            ctx.fill(780, cy + 14, 780 + (int) (420 * pct / 100f), cy + 20, Palette.GREEN);
            draw(ctx, pct + "%", 1208, cy + 12, 0xFF8A8A8A);
        }

        // new map card
        ctx.fill(760, 440, 1220, 620, Palette.panel(220));
        ctx.fill(760, 440, 1220, 444, 0xFFE8A13A);
        drawScaled(ctx, "NEW MAP", 780, 456, 0xFFE8A13A, 1.6f);
        drawScaled(ctx, "CHALET", 780, 488, Palette.WHITE, 2.4f);
        draw(ctx, "A snowbound chalet. 44x28 yard, glass perimeter,", 780, 528, 0xFFB0B0B0);
        draw(ctx, "oak hostage cabin and a lime extraction pad.", 780, 542, 0xFFB0B0B0);
        draw(ctx, "best of three  ·  no respawn", 780, 568, 0xFF8A8A8A);
        ctx.fill(780, 590, 1080, 592, 0xFF2A3A4A);

        if (statusTicks > 0) {
            statusTicks--;
            draw(ctx, status, 70, 690, Palette.YELLOW);
        }
        draw(ctx, "fpscraft 1.0.0  ·  fabric 1.20.1  ·  java 21", 940, 690, 0xFF6A6A6A);

        m.pop();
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
        // tabs
        int tx = 70;
        for (int i = 0; i < TABS.length; i++) {
            int tw = textRenderer.getWidth(TABS[i]) + 30;
            if (sx >= tx && sx <= tx + tw && sy >= 140 && sy <= 170) {
                tab = i;
                return true;
            }
            tx += tw + 8;
        }
        // modes
        int y = 200;
        for (int i = 0; i < MODES.length; i++) {
            if (sx >= 70 && sx <= 470 && sy >= y && sy <= y + 54) {
                if (i == 0) quickMatch();
                else {
                    status = MODES[i] + " is not part of this build.";
                    statusTicks = 100;
                }
                return true;
            }
            y += 64;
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
