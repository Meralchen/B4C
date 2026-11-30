package com.fpscraft.client.screen;

import com.fpscraft.client.ClientGameState;
import com.fpscraft.game.GameClass;
import com.fpscraft.game.MatchState;
import com.fpscraft.game.Team;
import com.fpscraft.game.Gadget;
import com.fpscraft.net.FpsNet;
import com.fpscraft.util.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;

/**
 * The 10 s loadout screen: five stone class rows at x=45, three intel panels at
 * x=465 and a live 3D operator at x~1020. It opens by itself and closes when the
 * server leaves the LOADOUT phase.
 */
public class LoadoutScreen extends Screen {
    private static final float W = 1280f;
    private static final float H = 720f;
    private static final int ROW_X = 45;
    private static final int ROW_W = 365;
    private static final int ROW_H = 80;
    private static final int ROW_STEP = 96;
    private static final int ROW_TOP = 180;

    private float scale = 1f;
    private float ox;
    private float oy;
    private int selected = 0;

    public LoadoutScreen() {
        super(Text.literal("LOADOUT"));
    }

    @Override
    protected void init() {
        super.init();
        if (client != null && client.player != null) {
            GameClass cls = com.fpscraft.game.GameManager.get() != null
                    ? GameClass.ASSAULT : GameClass.ASSAULT;
            selected = cls.ordinal();
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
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

        ctx.fill(0, 0, sw, sh, 0xFF080808);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(ox, oy, 0);
        m.scale(scale, scale, 1f);

        // backdrop: dark chalet photo stand-in, vignette bands
        ctx.fill(0, 0, (int) W, (int) H, 0xFF0B0E12);
        ctx.fill(0, 0, (int) W, 90, 0xFF12161C);
        ctx.fill(0, (int) H - 60, (int) W, (int) H, 0xFF12161C);

        // ATTACK badge 245x50 at (55,40) + mission line under it
        int badgeColor = 0xFF2A4A6A;
        ctx.fill(55, 40, 55 + 245, 40 + 50, Palette.panel(235));
        ctx.fill(55, 40, 55 + 5, 40 + 50, Palette.BLUE);
        drawScaled(ctx, "ATTACK", 75, 52, Palette.BLUE, 2.0f);
        draw(ctx, "mission: extract the hostage", 57, 98, Palette.withAlpha(0xFFFFFF, 190));

        // LOADOUT title centred
        drawCentered(ctx, "LOADOUT", W / 2f, 58, Palette.WHITE, 2.6f);

        // five stone class rows
        for (int i = 0; i < GameClass.values().length; i++) {
            GameClass c = GameClass.values()[i];
            int ry = ROW_TOP + i * ROW_STEP;
            boolean sel = i == selected;
            ctx.fill(ROW_X, ry, ROW_X + ROW_W, ry + ROW_H, sel ? 0xE62A2A2A : 0xD01A1A1A);
            ctx.fill(ROW_X, ry, ROW_X + 3, ry + ROW_H, sel ? Palette.BLUE : 0xFF3A3A3A);
            ctx.fill(ROW_X, ry, ROW_X + ROW_W, ry + 1, 0x33FFFFFF);
            drawScaled(ctx, c.display.toUpperCase(), ROW_X + 18, ry + 12, sel ? Palette.WHITE : 0xFF9A9A9A, 1.6f);
            draw(ctx, c.primary.display + "  /  " + c.secondary.display, ROW_X + 18, ry + 38,
                    sel ? Palette.YELLOW : 0xFF7A7A7A);
            StringBuilder gadgets = new StringBuilder();
            for (GameClass.GadgetStack gs : c.gadgets) {
                if (gadgets.length() > 0) gadgets.append("   ");
                gadgets.append(gs.gadget().display).append(" x").append(gs.count());
            }
            draw(ctx, gadgets.toString(), ROW_X + 18, ry + 56, 0xFF8A8A8A);
            // head portrait right-aligned inside the row
            int px = ROW_X + ROW_W - 72;
            ctx.fill(px, ry + 8, px + 64, ry + 72, 0x66101010);
            InventoryScreen.drawEntity(ctx, px + 32, ry + 70, 34, px + 32 - mouseX, ry + 40 - mouseY, mc.player);
            if (sel) {
                ctx.fill(ROW_X + ROW_W - 6, ry, ROW_X + ROW_W, ry + ROW_H, Palette.BLUE);
            }
        }

        // three panels at x=465
        GameClass sel = GameClass.values()[selected];
        drawPanel(ctx, 465, 180, 240, 160, "PRIMARY", sel.primary.display,
                String.format("%.0f dmg  %d rpm", sel.primary.damage, sel.primary.rpm),
                String.format("mag %d / %d   reload %.1fs", sel.primary.magazine, sel.primary.reserve,
                        sel.primary.reloadSeconds), sel.primary.accent);
        drawPanel(ctx, 465, 365, 240, 160, "SECONDARY", sel.secondary.display,
                String.format("%.0f dmg  %d rpm", sel.secondary.damage, sel.secondary.rpm),
                String.format("mag %d / %d   reload %.1fs", sel.secondary.magazine, sel.secondary.reserve,
                        sel.secondary.reloadSeconds), sel.secondary.accent);
        drawPanel(ctx, 465, 545, 240, 115, "GADGETS",
                sel.gadgets.get(0).gadget().display + " x" + sel.gadgets.get(0).count(),
                sel.gadgets.size() > 1 ? sel.gadgets.get(1).gadget().display + " x" + sel.gadgets.get(1).count()
                        : "4 x 64 oak planks",
                "4 x 64 oak planks", 0xFF8A8A8A);

        // 3D operator at x~1020
        int opX = 1020;
        ctx.fill(opX - 110, 170, opX + 110, 640, 0x33000000);
        InventoryScreen.drawEntity(ctx, opX, 600, 110, opX - mouseX, 400 - mouseY, mc.player);
        drawCentered(ctx, mc.player == null ? "OPERATOR" : mc.player.getGameProfile().getName().toUpperCase(),
                opX, 620, Palette.WHITE, 1.2f);
        ctx.fill(opX - 80, 644, opX + 80, 646, teamColor());

        // bottom bar
        draw(ctx, "ENTER  deploy", 55, 682, Palette.withAlpha(0xFFFFFF, 200));
        int left = Math.max(0, 10 - (ClientGameState.hud == null ? 0 : ClientGameState.hud.phaseTicks() / 20));
        draw(ctx, "LOADOUT CLOSES IN " + left + "s", 55, 700, Palette.YELLOW);
        draw(ctx, "1-5 select class  ·  click a row  ·  kit is granted on spawn",
                W / 2f - 190, 700, 0xFF8A8A8A);

        m.pop();
    }

    private int teamColor() {
        int t = ClientGameState.myTeam();
        return t == Team.BRAVO.ordinal() ? Palette.RED : Palette.BLUE;
    }

    private void drawPanel(DrawContext ctx, int x, int y, int w, int h, String label, String title, String line1,
                           String line2, int accent) {
        ctx.fill(x, y, x + w, y + h, Palette.panel(220));
        ctx.fill(x, y, x + w, y + 3, accent);
        draw(ctx, label, x + 14, y + 12, 0xFFB8BE5A);
        drawScaled(ctx, title, x + 14, y + 30, Palette.WHITE, 1.4f);
        draw(ctx, line1, x + 14, y + 62, 0xFFB0B0B0);
        draw(ctx, line2, x + 14, y + 78, 0xFF8A8A8A);
        // simple weapon silhouette (weapon panels only)
        if (!"GADGETS".equals(label)) {
            ctx.fill(x + 14, y + h - 20, x + w - 60, y + h - 14, accent);
            ctx.fill(x + w - 72, y + h - 24, x + w - 58, y + h - 10, accent);
            ctx.fill(x + 20, y + h - 26, x + 34, y + h - 20, Palette.withAlpha(accent, 200));
        }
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

    private void drawCentered(DrawContext ctx, String s, float cx, float y, int color, float sc) {
        float w = textRenderer.getWidth(s) * sc;
        drawScaled(ctx, s, cx - w / 2f, y, color, sc);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float sx = (float) ((mouseX - ox) / scale);
        float sy = (float) ((mouseY - oy) / scale);
        for (int i = 0; i < GameClass.values().length; i++) {
            int ry = ROW_TOP + i * ROW_STEP;
            if (sx >= ROW_X && sx <= ROW_X + ROW_W && sy >= ry && sy <= ry + ROW_H) {
                selected = i;
                PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
                buf.writeString(GameClass.values()[i].id);
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(FpsNet.CLASS, buf);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void tick() {
        if (ClientGameState.phase() != MatchState.LOADOUT && client != null) {
            client.setScreen(null);
        }
    }
}
