package com.fpscraft.client.screen;

import com.fpscraft.client.ClientGameState;
import com.fpscraft.game.CgmLoadout;
import com.fpscraft.game.Gadget;
import com.fpscraft.game.GameClass;
import com.fpscraft.game.MatchState;
import com.fpscraft.game.Team;
import com.fpscraft.game.WeaponStats;
import com.fpscraft.net.FpsNet;
import com.fpscraft.util.Palette;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;

/**
 * The loadout screen, laid out from the reference footage: the Attack chip and
 * mission line at the top left, a big LOADOUT title, five stone class rows down
 * the left, the primary/secondary/gadget panels in the middle and a live 3D
 * operator on the right holding the selected weapon.
 */
public class LoadoutScreen extends Screen {
    private static final float W = 1280f;
    private static final float H = 720f;
    private static final int ROW_X = 53;
    private static final int ROW_W = 348;
    private static final int ROW_H = 90;
    private static final int ROW_STEP = 107;
    private static final int ROW_TOP = 168;
    private static final int PANEL_X = 473;
    private static final int PANEL_W = 327;

    private float scale = 1f;
    private float ox;
    private float oy;
    private int selected;

    public LoadoutScreen() {
        super(Text.literal("LOADOUT"));
    }

    @Override
    protected void init() {
        super.init();
        if (ClientGameState.hud != null) {
            selected = GameClass.byId(ClientGameState.hud.myClass()).ordinal();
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

        ctx.fill(0, 0, sw, sh, 0xFF06070A);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(ox, oy, 0);
        m.scale(scale, scale, 1f);

        // dim chalet backdrop with a vignette, as in the footage
        ctx.fill(0, 0, (int) W, (int) H, 0xFF14181E);
        for (int i = 0; i < 12; i++) {
            int inset = i * 22;
            ctx.fill(inset, inset, (int) W - inset, inset + 1, 0x18FFFFFF);
        }
        ctx.fill(0, 0, (int) W, 100, 0x66080A0D);
        ctx.fill(0, (int) H - 70, (int) W, (int) H, 0x66080A0D);

        // Attack chip + mission line
        int chipW = 226;
        ctx.fill(50, 34, 50 + chipW, 34 + 48, 0xFF2F9BE0);
        ctx.fill(50, 36, 50 + chipW, 38, 0x44FFFFFF);
        drawScaled(ctx, "Attack", 66, 46, Palette.WHITE, 2.6f);
        // sword tick on the right of the chip
        ctx.fill(50 + chipW - 44, 52, 50 + chipW - 38, 66, Palette.WHITE);
        ctx.fill(50 + chipW - 34, 58, 50 + chipW - 28, 72, Palette.WHITE);
        drawScaled(ctx, "Rescue the hostage.", 52, 92, Palette.WHITE, 1.7f);

        drawScaled(ctx, "LOADOUT", 633, 30, Palette.WHITE, 4.0f);

        // five stone class rows
        for (int i = 0; i < GameClass.values().length; i++) {
            GameClass c = GameClass.values()[i];
            int ry = ROW_TOP + i * ROW_STEP;
            boolean sel = i == selected;
            ctx.fill(ROW_X, ry, ROW_X + ROW_W, ry + ROW_H, sel ? 0xFF565A5E : 0xFF42464A);
            ctx.fill(ROW_X, ry, ROW_X + ROW_W, ry + 3, sel ? 0xFF7C8288 : 0xFF585D62);
            ctx.fill(ROW_X, ry + ROW_H - 3, ROW_X + ROW_W, ry + ROW_H, 0xFF24272A);
            if (sel) {
                ctx.fill(ROW_X - 3, ry, ROW_X, ry + ROW_H, Palette.WHITE);
            }
            drawScaled(ctx, c.display, ROW_X + 22, ry + 26, Palette.WHITE, 2.6f);
        }

        GameClass sel = GameClass.values()[selected];
        String primary = CgmLoadout.present() ? CgmLoadout.primary(sel).label() : sel.primary.display;
        String secondary = CgmLoadout.present() ? CgmLoadout.secondary(sel).label() : sel.secondary.display;

        drawWeaponPanel(ctx, PANEL_X, 170, PANEL_W, 168, "Primary Weapon", primary, sel.primary);
        drawWeaponPanel(ctx, PANEL_X, 356, PANEL_W, 150, "Secondary Weapon", secondary, sel.secondary);
        drawGadgetPanel(ctx, PANEL_X, 522, PANEL_W, 132, sel);

        // live 3D operator
        int opX = 1000;
        ctx.fill(opX - 150, 150, opX + 150, 660, 0x22000000);
        if (mc.player != null) {
            InventoryScreen.drawEntity(ctx, opX, 620, 120, opX - mouseX, 380 - mouseY, mc.player);
        }
        drawCentered(ctx, mc.player == null ? "OPERATOR" : mc.player.getGameProfile().getName(),
                opX, 632, Palette.WHITE, 1.4f);
        ctx.fill(opX - 90, 652, opX + 90, 654, teamColor());

        // footer
        draw(ctx, "ENTER  deploy", 53, 676, Palette.withAlpha(0xFFFFFF, 200));
        int left = Math.max(0, 10 - (ClientGameState.hud == null ? 0 : ClientGameState.hud.phaseTicks() / 20));
        draw(ctx, "LOADOUT CLOSES IN " + left + "s", 53, 694, Palette.YELLOW);
        draw(ctx, "1-5 select class  ·  click a row  ·  kit is granted on spawn",
                633 - 150, 694, 0xFF8A8A8A);

        m.pop();
    }

    private int teamColor() {
        return ClientGameState.myTeam() == Team.BRAVO.ordinal() ? Palette.RED : Palette.BLUE;
    }

    private void drawWeaponPanel(DrawContext ctx, int x, int y, int w, int h, String label, String name,
                                 WeaponStats stats) {
        ctx.fill(x, y, x + w, y + h, 0xCC1B1E22);
        ctx.fill(x, y, x + w, y + 1, 0x33FFFFFF);
        draw(ctx, label, x + 14, y + 12, 0xFFBFC4C9);
        drawWeaponSilhouette(ctx, x + w / 2 - 90, y + 34, stats);
        drawCentered(ctx, name, x + w / 2f, y + h - 26, Palette.WHITE, 1.2f);
    }

    /** Blocky white side view of the weapon, in the spirit of the panel art. */
    private void drawWeaponSilhouette(DrawContext ctx, int x, int y, WeaponStats stats) {
        int c = 0xFFE9ECEF;
        int len = stats.pellets > 1 ? 140 : 150;
        ctx.fill(x, y + 34, x + len, y + 44, c);
        ctx.fill(x + 18, y + 24, x + 76, y + 34, c);
        ctx.fill(x + 26, y + 44, x + 40, y + 68, c);
        ctx.fill(x + len - 34, y + 28, x + len - 18, y + 34, c);
        ctx.fill(x + 44, y + 18, x + 66, y + 24, c);
        if (stats.pellets > 1) {
            ctx.fill(x + 12, y + 44, x + len - 40, y + 52, c);
        }
        if (stats.magazine > 12) {
            ctx.fill(x + 54, y + 44, x + 68, y + 74, c);
        }
    }

    private void drawGadgetPanel(DrawContext ctx, int x, int y, int w, int h, GameClass sel) {
        ctx.fill(x, y, x + w, y + h, 0xCC1B1E22);
        ctx.fill(x, y, x + w, y + 1, 0x33FFFFFF);
        drawCentered(ctx, "Gadgets", x + w / 2f, y + 10, 0xFFBFC4C9, 1.0f);
        int n = sel.gadgets.size();
        for (int i = 0; i < n; i++) {
            GameClass.GadgetStack gs = sel.gadgets.get(i);
            float cx = x + w * (i + 0.5f) / n;
            drawGrenade(ctx, (int) cx - 9, y + 40, gs.gadget());
            drawCentered(ctx, gs.gadget().display, cx, y + 76, Palette.WHITE, 0.9f);
            drawCentered(ctx, "x" + gs.count(), cx + 22, y + 62, 0xFFBFC4C9, 0.9f);
        }
        String ammo = CgmLoadout.present() ? "Reserve rounds are issued with the kit" : "Ammo is carried in the gun";
        drawCentered(ctx, ammo, x + w / 2f, y + h - 18, 0xFF7E858C, 0.9f);
    }

    private void drawGrenade(DrawContext ctx, int x, int y, Gadget gadget) {
        int c = gadget == Gadget.FRAG ? 0xFF5E7A4A : 0xFF3F6FA8;
        ctx.fill(x + 4, y + 8, x + 14, y + 30, c);
        ctx.fill(x + 7, y + 2, x + 11, y + 8, 0xFF9AA0A6);
        ctx.fill(x + 12, y + 1, x + 18, y + 6, 0xFF9AA0A6);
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
                ClientPlayNetworking.send(FpsNet.CLASS, buf);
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
