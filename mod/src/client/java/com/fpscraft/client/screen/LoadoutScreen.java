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

        // snowy chalet backdrop, defocused: cold band on top, bright snow lower down
        ctx.fill(0, 0, (int) W, (int) H, 0xFF39434F);
        for (int i = 0; i < 18; i++) {
            int shade = 0x38 + (i * 5) % 34;
            ctx.fill(0, i * 40, (int) W, i * 40 + 40, (shade << 24) | 0x8C99A6);
        }
        for (int i = 0; i < 10; i++) {
            int x = 60 + i * 130;
            ctx.fill(x, 300 - (i * 53) % 150, x + 170, 470, 0x22A8B6C4);
        }
        ctx.fill(0, 460, (int) W, (int) H, 0x55D6DEE8);
        ctx.fill(0, 0, (int) W, (int) H, 0x66101418);
        for (int i = 0; i < 12; i++) {
            int inset = i * 22;
            ctx.fill(inset, inset, (int) W - inset, inset + 1, 0x18FFFFFF);
        }
        ctx.fill(0, 0, (int) W, 100, 0x66080A0D);
        ctx.fill(0, (int) H - 70, (int) W, (int) H, 0x66080A0D);

        // Attack chip + mission line
        int chipW = 250;
        ctx.fill(46, 30, 46 + chipW, 30 + 56, 0xFF2F9BE0);
        ctx.fill(46, 32, 46 + chipW, 34, 0x55FFFFFF);
        drawScaled(ctx, "Attack", 62, 42, Palette.WHITE, 3.0f);
        // crossed swords in a lighter tile on the right of the chip
        ctx.fill(46 + chipW - 52, 36, 46 + chipW - 8, 80, 0xFF4FB2F0);
        ctx.fill(46 + chipW - 44, 46, 46 + chipW - 38, 70, Palette.WHITE);
        ctx.fill(46 + chipW - 34, 42, 46 + chipW - 28, 66, Palette.WHITE);
        ctx.fill(46 + chipW - 26, 62, 46 + chipW - 16, 68, Palette.WHITE);
        drawScaled(ctx, "Rescue the hostage.", 48, 94, Palette.WHITE, 2.0f);

        drawScaled(ctx, "LOADOUT", 560, 20, Palette.WHITE, 5.2f);

        // five stone class rows
        for (int i = 0; i < GameClass.values().length; i++) {
            GameClass c = GameClass.values()[i];
            int ry = ROW_TOP + i * ROW_STEP;
            boolean sel = i == selected;
            ctx.fill(ROW_X, ry, ROW_X + ROW_W, ry + ROW_H, sel ? 0xFF565A5E : 0xFF42464A);
            ctx.fill(ROW_X, ry, ROW_X + ROW_W, ry + 4, sel ? 0xFF8E959B : 0xFF6A7076);
            ctx.fill(ROW_X, ry, ROW_X + 4, ry + ROW_H, sel ? 0xFF7C8288 : 0xFF585D62);
            ctx.fill(ROW_X, ry + ROW_H - 4, ROW_X + ROW_W, ry + ROW_H, 0xFF23272B);
            ctx.fill(ROW_X + ROW_W - 4, ry, ROW_X + ROW_W, ry + ROW_H, 0xFF2A2E33);
            if (sel) {
                ctx.fill(ROW_X - 4, ry, ROW_X, ry + ROW_H, Palette.WHITE);
            }
            drawScaled(ctx, c.display, ROW_X + 24, ry + 28, Palette.WHITE, 3.0f);
            if (i == 1) {
                // teammate head beside Recon, as in the footage
                ctx.fill(ROW_X + ROW_W - 64, ry + 26, ROW_X + ROW_W - 30, ry + 60, 0xFF3A2B22);
                ctx.fill(ROW_X + ROW_W - 60, ry + 30, ROW_X + ROW_W - 34, ry + 44, 0xFFE8B98F);
                ctx.fill(ROW_X + ROW_W - 56, ry + 36, ROW_X + ROW_W - 52, ry + 40, 0xFF2A2A2A);
                ctx.fill(ROW_X + ROW_W - 42, ry + 36, ROW_X + ROW_W - 38, ry + 40, 0xFF2A2A2A);
            }
        }

        GameClass sel = GameClass.values()[selected];
        String primary = CgmLoadout.present() ? CgmLoadout.primary(sel).label() : sel.primary.display;
        String secondary = CgmLoadout.present() ? CgmLoadout.secondary(sel).label() : sel.secondary.display;

        drawWeaponPanel(ctx, PANEL_X, 170, PANEL_W, 168, "Primary Weapon", primary, sel.primary);
        drawWeaponPanel(ctx, PANEL_X, 356, PANEL_W, 150, "Secondary Weapon", secondary, sel.secondary);
        drawGadgetPanel(ctx, PANEL_X, 522, PANEL_W, 132, sel);

        // live 3D operator
        int opX = 1006;
        ctx.fill(opX - 200, 96, opX + 200, 700, 0x1A000000);
        if (mc.player != null) {
            // feet just above the footer, tall enough to fill the right third
            InventoryScreen.drawEntity(ctx, opX, 646, 190, opX - mouseX, 360 - mouseY, mc.player);
        } else {
            operatorPlaceholder(ctx, opX);
        }
        drawCentered(ctx, mc.player == null ? "OPERATOR" : mc.player.getGameProfile().getName(),
                opX, 668, Palette.WHITE, 1.5f);
        ctx.fill(opX - 96, 688, opX + 96, 690, teamColor());

        // footer: the footage has no hint row, only the countdown
        int left = Math.max(0, 10 - (ClientGameState.hud == null ? 0 : ClientGameState.hud.phaseTicks() / 20));
        drawScaled(ctx, "LOADOUT CLOSES IN " + left + "s", 53, 690, Palette.YELLOW, 1.1f);

        m.pop();
    }

    /** Blocky stand-in used before the server spawns the client player. */
    private void operatorPlaceholder(DrawContext ctx, int cx) {
        int feet = 640;
        int skin = 0xFFE0B18F;
        int shirt = 0xFF3E5C8A;
        int pants = 0xFF2E3440;
        ctx.fill(cx - 22, feet - 190, cx + 22, feet - 146, skin);          // head
        ctx.fill(cx - 34, feet - 146, cx + 34, feet - 66, shirt);          // torso
        ctx.fill(cx - 34, feet - 146, cx - 18, feet - 60, shirt);          // left arm
        ctx.fill(cx + 34, feet - 140, cx + 54, feet - 96, shirt);          // right arm (raised)
        ctx.fill(cx - 30, feet - 66, cx - 6, feet, pants);                 // legs
        ctx.fill(cx + 6, feet - 66, cx + 30, feet, pants);
        ctx.fill(cx - 30, feet - 60, cx + 30, feet - 48, 0xFF20242A);      // rifle body
        ctx.fill(cx + 22, feet - 64, cx + 34, feet - 52, 0xFF20242A);      // stock
    }

    private int teamColor() {
        return ClientGameState.myTeam() == Team.BRAVO.ordinal() ? Palette.RED : Palette.BLUE;
    }

    private void drawWeaponPanel(DrawContext ctx, int x, int y, int w, int h, String label, String name,
                                 WeaponStats stats) {
        ctx.fill(x, y, x + w, y + h, 0xD93A4048);
        ctx.fill(x, y, x + w, y + 3, 0x44FFFFFF);
        ctx.fill(x, y + h - 3, x + w, y + h, 0x33000000);
        drawScaled(ctx, label, x + 14, y + 10, 0xFFE4E8EC, 1.15f);
        drawWeaponSilhouette(ctx, x + w / 2 - 90, y + 34, stats);
        drawCentered(ctx, name, x + w / 2f, y + h - 26, Palette.WHITE, 1.2f);
    }

    /** Blocky white side view of the weapon, in the spirit of the panel art. */
    private void drawWeaponSilhouette(DrawContext ctx, int x, int y, WeaponStats stats) {
        int c = 0xFFE9ECEF;
        int len = stats.pellets > 1 ? 178 : 190;
        ctx.fill(x, y + 34, x + len, y + 46, c);
        ctx.fill(x + 22, y + 22, x + 96, y + 34, c);
        ctx.fill(x + 30, y + 46, x + 48, y + 76, c);
        ctx.fill(x + len - 42, y + 26, x + len - 22, y + 34, c);
        ctx.fill(x + 54, y + 14, x + 82, y + 22, c);
        if (stats.pellets > 1) {
            ctx.fill(x + 12, y + 44, x + len - 40, y + 52, c);
        }
        if (stats.magazine > 12) {
            ctx.fill(x + 54, y + 44, x + 68, y + 74, c);
        }
    }

    private void drawGadgetPanel(DrawContext ctx, int x, int y, int w, int h, GameClass sel) {
        ctx.fill(x, y, x + w, y + h, 0xD93A4048);
        ctx.fill(x, y, x + w, y + 3, 0x44FFFFFF);
        ctx.fill(x, y + h - 3, x + w, y + h, 0x33000000);
        drawCentered(ctx, "Gadgets", x + w / 2f, y + 10, 0xFFE4E8EC, 1.15f);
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
