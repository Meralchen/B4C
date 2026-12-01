package com.fpscraft.client;

import com.fpscraft.game.MatchState;
import com.fpscraft.game.WeaponStats;
import com.fpscraft.item.Ammo;
import com.fpscraft.item.GunItem;
import com.fpscraft.net.HudPayload;
import com.fpscraft.util.Palette;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the whole FPS interface on a 1280x720 virtual canvas scaled to the real
 * window. At 1280x720 the scale is exactly 1.0, so every coordinate below is the
 * measured pixel number from the spec; at 1920x1080 the same composition is
 * scaled by 0.75 of the scaled-GUI space, anchored to the framebuffer centre.
 */
public class HudRenderer implements HudRenderCallback {
    /** Frames drawn with the FPS HUD; the capture harness syncs screenshots to this. */
    public static volatile int frames;

    public static final float W = 1280f;
    public static final float H = 720f;

    private static final Identifier ICONS = new Identifier("textures/gui/icons.png");
    private static final Identifier WIDGETS = new Identifier("textures/gui/widgets.png");
    private static final Identifier FACES = new Identifier("fpscraft", "textures/gui/faces.png");

    private final List<FeedView> feedViews = new ArrayList<>();
    private String lastFeedHead = "";
    private int killPopupTicks;
    private String killPopupVictim = "";
    private String killPopupWeapon = "";

    private static class FeedView {
        final HudPayload.Feed feed;
        final int born;

        FeedView(HudPayload.Feed feed, int born) {
            this.feed = feed;
            this.born = born;
        }
    }

    @Override
    public void onHudRender(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        HudPayload hud = ClientGameState.hud;
        MatchState phase = ClientGameState.phase();
        if (!CaptureHarness.suppressHud()) {
            begin(ctx);
            switch (phase) {
                case QUEUE -> drawQueueCard(ctx, mc, hud);
                case MATCH_FOUND -> drawMatchFound(ctx, mc, hud);
                case MAP_INTRO -> drawMapIntro(ctx, mc, hud);
                case LOADOUT -> {
                    // The loadout screen owns the frame.
                }
                case LIVE -> {
                    drawLive(ctx, mc, hud);
                    if (ClientGameState.tabHeld) {
                        rect(ctx, 0, 0, W, H, 0x99000000);
                        drawTabRoster(ctx, mc, hud);
                    }
                }
                case ROUND_END -> {
                    drawLive(ctx, mc, hud);
                    drawRoundEnd(ctx, mc, hud);
                }
                case MATCH_END -> drawMatchEnd(ctx, mc, hud);
                case CELEBRATION -> drawCelebration(ctx, mc, hud);
            }
            if (ClientGameState.killcamTicks > 0) drawKillcam(ctx, mc);
            drawNotifications(ctx, mc);
            end(ctx);
        }
        frames++;
    }

    // ------------------------------------------------------------------ canvas

    private float uiScale;
    private float offsetX;
    private float offsetY;

    private void begin(DrawContext ctx) {
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        uiScale = Math.min(w / W, h / H);
        offsetX = (w - W * uiScale) / 2f;
        offsetY = (h - H * uiScale) / 2f;
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(offsetX, offsetY, 0);
        m.scale(uiScale, uiScale, 1f);
    }

    private void end(DrawContext ctx) {
        ctx.getMatrices().pop();
    }

    private void rect(DrawContext ctx, float x, float y, float w, float h, int color) {
        ctx.fill(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), color);
    }

    private void panel(DrawContext ctx, float x, float y, float w, float h, int alpha) {
        rect(ctx, x, y, w, h, Palette.panel(alpha));
        rect(ctx, x, y, w, 1, 0x40FFFFFF);
    }

    private void text(DrawContext ctx, String s, float x, float y, int color) {
        ctx.drawText(MinecraftClient.getInstance().textRenderer, s, Math.round(x), Math.round(y), color, true);
    }

    private void textCentered(DrawContext ctx, String s, float cx, float y, int color) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        text(ctx, s, cx - font.getWidth(s) / 2f, y, color);
    }

    private void textScaled(DrawContext ctx, String s, float x, float y, int color, float scale) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(scale, scale, 1f);
        ctx.drawText(MinecraftClient.getInstance().textRenderer, s, 0, 0, color, true);
        m.pop();
    }

    private void textScaledCentered(DrawContext ctx, String s, float cx, float y, int color, float scale) {
        float w = MinecraftClient.getInstance().textRenderer.getWidth(s) * scale;
        textScaled(ctx, s, cx - w / 2f, y, color, scale);
    }

    /** Big outlined display text: hard 2 px shadow in every direction. */
    private void textOutlined(DrawContext ctx, String s, float cx, float y, int color, float scale) {
        float w = MinecraftClient.getInstance().textRenderer.getWidth(s) * scale;
        float x = cx - w / 2f;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) continue;
                textScaled(ctx, s, x + dx * 2, y + dy * 2, 0xD0000000, scale);
            }
        }
        textScaled(ctx, s, x, y, color, scale);
    }

    private void face(DrawContext ctx, String name, float x, float y, float size) {
        int idx = Math.floorMod(name.hashCode(), 32);
        int u = (idx % 8) * 16;
        int v = (idx / 8) * 16;
        ctx.drawTexture(FACES, Math.round(x), Math.round(y), Math.round(size), Math.round(size),
                u, v, 16, 16, 128, 64);
    }

    private void pill(DrawContext ctx, float x, float y, float w, float h, int color) {
        rect(ctx, x, y, w, h, color);
        rect(ctx, x, y, w, 1, Palette.withAlpha(0xFFFFFF, 60));
    }

    private static String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    // ------------------------------------------------------------------ LIVE

    private void drawLive(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        if (h == null) return;
        drawTabStrip(ctx, h);
        drawObjective(ctx, h);
        drawWaypoints(ctx, mc, h);
        drawKillFeed(ctx, mc, h);
        drawHeartsAndHotbar(ctx, mc);
        drawAmmo(ctx, mc);
        drawCrosshair(ctx, mc);
        drawRoundBanner(ctx, h);
        drawKillPopup(ctx, mc);
    }

    /**
     * Objective markers, drawn through walls the way the waypoint mod does in the
     * reference footage: a pin on the hostage pad and one on the extraction.
     */
    private void drawWaypoints(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        if (h == null || mc.player == null || mc.gameRenderer == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d eye = camera.getPos();
        Quaternionf inverse = new Quaternionf(camera.getRotation()).conjugate();
        double fov = Math.toRadians(mc.options.getFov().getValue());
        double focal = (H / 2.0) / Math.tan(fov / 2.0);
        for (HudPayload.Waypoint w : h.waypoints()) {
            Vector3f v = new Vector3f((float) (w.x() - eye.x), (float) (w.y() - eye.y),
                    (float) (w.z() - eye.z));
            v.rotate(inverse);
            double depth = -v.z;
            if (depth < 0.4) continue;
            double sx = 640 + v.x / depth * focal;
            double sy = 360 - v.y / depth * focal;
            if (sx < 24 || sx > W - 24 || sy < 24 || sy > H - 90) continue;
            int color = w.kind() == 1 ? 0xFF57D3E8 : 0xFFFFC24B;
            double distance = Math.sqrt(Math.pow(w.x() - eye.x, 2) + Math.pow(w.y() - eye.y, 2)
                    + Math.pow(w.z() - eye.z, 2));
            // pin: a stem with a round head, then the label and the range
            rect(ctx, (float) sx - 1, (float) sy, 3, 11, 0xE6000000);
            rect(ctx, (float) sx - 1, (float) sy, 2, 10, color);
            rect(ctx, (float) sx - 5, (float) sy - 8, 10, 8, 0xE6000000);
            rect(ctx, (float) sx - 4, (float) sy - 7, 8, 6, color);
            String range = Math.round(distance) + "m";
            textCentered(ctx, w.label(), (float) sx, (float) sy - 24, 0xFFF4F4F4);
            textCentered(ctx, range, (float) sx, (float) sy - 14, 0xFFB9BFC6);
        }
    }

    private void drawScoreTile(DrawContext ctx, float x, float y, int score, int teamColor) {
        rect(ctx, x, y, 40, 44, Palette.panel(230));
        rect(ctx, x, y, 40, 2, teamColor);
        textScaledCentered(ctx, String.valueOf(score), x + 20, y + 14, Palette.WHITE, 1.6f);
    }

    /**
     * Top-left mission line from the footage: the side in a cyan chip with a
     * tick, then the objective underneath in plain white text.
     */
    private void drawObjective(DrawContext ctx, HudPayload h) {
        boolean attack = h.myTeam() == 0;
        String side = attack ? "Attack" : "Defend";
        int chipW = mc().textRenderer.getWidth(side) + 18;
        float x = 16;
        float y = 10;
        rect(ctx, x, y, chipW, 15, 0xFF2F9BE0);
        rect(ctx, x + 1, y + 1, chipW - 2, 1, 0x55FFFFFF);
        text(ctx, side, x + 6, y + 4, Palette.WHITE);
        // tick glyph
        rect(ctx, x + chipW - 9, y + 5, 2, 2, Palette.WHITE);
        rect(ctx, x + chipW - 8, y + 6, 2, 2, Palette.WHITE);
        rect(ctx, x + chipW - 7, y + 4, 2, 2, Palette.WHITE);
        String line = attack ? "Rescue the Hostage" : "Prevent the rescue";
        text(ctx, line, x, y + 18, Palette.WHITE);
        if (h.timerSeconds() <= 30 && ClientGameState.phase() == MatchState.LIVE) {
            text(ctx, String.format("%d:%02d", h.timerSeconds() / 60, h.timerSeconds() % 60), x,
                    y + 30, h.timerSeconds() <= 10 ? Palette.RED : Palette.YELLOW);
        }
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    private void drawRoundBanner(DrawContext ctx, HudPayload h) {
        int ticks = h.titleTicks();
        if (ticks > 120 || ClientGameState.phase() == MatchState.ROUND_END) return;
        float t = Math.min(1f, ticks / 14f);
        float s = ClientGameState.easeOutBack(t);
        int y = 150;
        rect(ctx, 640 - 140 * s, y - 8, 280 * s, 2, Palette.withAlpha(0xFFFFFF, 180));
        int secs = Math.max(0, h.timerSeconds());
        textOutlined(ctx, String.format("TIME: %d:%02d", secs / 60, secs % 60), 640, y,
                Palette.WHITE, 2.0f);
        textCentered(ctx, "HOSTAGE RESCUE", 640, y + 34, Palette.withAlpha(0xFFFFFF, 170));
        rect(ctx, 640 - 140 * s, y + 50, 280 * s, 2, Palette.withAlpha(0xFFFFFF, 180));
    }

    /**
     * Hearts, absorption row and hotbar at twice vanilla's UI size, which is the
     * proportion the footage shows (the bar spans about 28% of the frame width).
     */
    private void drawHeartsAndHotbar(DrawContext ctx, MinecraftClient mc) {
        float s = 2.0f;
        float barW = 182 * s;
        float baseX = 640 - barW / 2f;
        float barY = H - 6 - 22 * s;
        float heartsY = barY - 13 * s;

        float health = mc.player.getHealth();
        for (int i = 0; i < 10; i++) {
            float x = baseX + 2 + i * 8 * s;
            ctx.drawTexture(ICONS, Math.round(x), Math.round(heartsY), Math.round(9 * s), Math.round(9 * s),
                    16, 0, 9, 9, 256, 256);
            float hp = health - i * 2f;
            if (hp >= 2f) {
                ctx.drawTexture(ICONS, Math.round(x), Math.round(heartsY), Math.round(9 * s), Math.round(9 * s),
                        52, 0, 9, 9, 256, 256);
            } else if (hp > 0f) {
                ctx.drawTexture(ICONS, Math.round(x), Math.round(heartsY), Math.round(9 * s), Math.round(9 * s),
                        61, 0, 9, 9, 256, 256);
            }
        }
        // absorption / armour row on the right, as in the footage
        float rightX = baseX + barW - 2 - 10 * 8 * s;
        for (int i = 0; i < 10; i++) {
            float x = rightX + i * 8 * s;
            rect(ctx, x, heartsY, 7 * s, 7 * s, 0xFF3A0A0A);
            rect(ctx, x + s, heartsY + s, 5 * s, 5 * s, 0xFFD8C24B);
            rect(ctx, x + s, heartsY + s, 5 * s, s, 0xFFF2E39A);
        }

        ctx.getMatrices().push();
        ctx.getMatrices().translate(baseX, barY, 0);
        ctx.getMatrices().scale(s, s, 1f);
        ctx.drawTexture(WIDGETS, 0, 0, 182, 22, 0, 0, 182, 22, 256, 256);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            int x = 3 + i * 20;
            if (!stack.isEmpty()) {
                ctx.drawItem(stack, x, 3);
                ctx.drawItemInSlot(mc.textRenderer, stack, x, 3);
            }
        }
        int sel = mc.player.getInventory().selectedSlot;
        int sx = 1 + sel * 20;
        rect(ctx, sx, 0, 22, 1, 0xFFFFFFFF);
        rect(ctx, sx, 21, 22, 1, 0xFFFFFFFF);
        rect(ctx, sx, 0, 1, 22, 0xFFFFFFFF);
        rect(ctx, sx + 21, 0, 1, 22, 0xFFFFFFFF);
        ctx.getMatrices().pop();
    }

    private void drawAmmo(DrawContext ctx, MinecraftClient mc) {
        ItemStack stack = mc.player.getMainHandStack();
        if (!(stack.getItem() instanceof GunItem gun)) return;
        WeaponStats s = gun.stats();
        int mag = Ammo.mag(stack, s);
        int reserve = Ammo.reserve(stack, s);
        boolean reloading = mc.player.getItemCooldownManager().isCoolingDown(gun);

        String name = s.display.toUpperCase();
        float pw = 196;
        float px = 1264 - pw;
        float py = 600;
        panel(ctx, px, py, pw, 104, 0xD0);
        rect(ctx, px, py, 3, 104, 0xFFFFC24B);
        text(ctx, name, px + 12, py + 10, 0xFFE8EDF2);

        String magStr = String.valueOf(mag);
        textScaled(ctx, magStr, px + 12, py + 26, mag == 0 ? Palette.RED : Palette.WHITE, 3.4f);
        String resStr = "/" + reserve;
        text(ctx, resStr, px + pw - 12 - mc.textRenderer.getWidth(resStr), py + 74, 0xFF9AA3AD);
        text(ctx, "AMMO", px + 12, py + 84, 0x80FFFFFF);
        if (reloading) {
            String r = "RELOADING";
            text(ctx, r, px + 12, py + 74, Palette.YELLOW);
        }
    }

    private void drawCrosshair(DrawContext ctx, MinecraftClient mc) {
        if (mc.player.isSpectator()) return;
        float cx = 640;
        float cy = 360;
        int gap = 2;
        int arm = 3;
        int color = 0xE6FFFFFF;
        rect(ctx, cx - gap - arm, cy, arm, 1, color);
        rect(ctx, cx + gap, cy, arm, 1, color);
        rect(ctx, cx, cy - gap - arm, 1, arm, color);
        rect(ctx, cx, cy + gap, 1, arm, color);
        if (ClientGameState.hitTicks > 0) {
            int col = ClientGameState.hitHeadshot ? Palette.RED : Palette.WHITE;
            for (int i = 0; i < 2; i++) {
                rect(ctx, cx - 9 + i, cy - 9 + i, 3, 1, col);
                rect(ctx, cx + 6 - i, cy - 9 + i, 3, 1, col);
                rect(ctx, cx - 9 + i, cy + 8 - i, 3, 1, col);
                rect(ctx, cx + 6 - i, cy + 8 - i, 3, 1, col);
            }
        }
    }

    private void drawKillFeed(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        syncFeed(h.feed());
        int y = 26;
        int shown = 0;
        for (FeedView view : feedViews) {
            if (shown >= 6) break;
            HudPayload.Feed f = view.feed;
            int age = (int) (ClientGameState.localTicks - view.born);
            if (age > 200) continue;
            float slide = age < 12 ? (1f - ClientGameState.easeOutBack(age / 12f)) * 220f : 0f;
            String k = trim(f.killer(), 12);
            String v = trim(f.victim(), 12);
            int kw = mc.textRenderer.getWidth(k) + 10;
            int vw = mc.textRenderer.getWidth(v) + 10;
            int total = kw + 16 + vw;
            float x = 1256 - total - slide;
            int teamColor = f.killerTeam() == 0 ? Palette.BLUE : Palette.RED;
            pill(ctx, x, y, kw, 12, Palette.withAlpha(teamColor, 220));
            text(ctx, k, x + 5, y + 2, Palette.WHITE);
            rect(ctx, x + kw + 4, y + 4, 8, 3, f.killerTeam() == 0 ? Palette.BLUE : Palette.RED);
            rect(ctx, x + kw + 8, y + 2, 3, 4, Palette.withAlpha(0xFFFFFF, 200));
            pill(ctx, x + kw + 16, y, vw, 12, Palette.panel(220));
            text(ctx, v, x + kw + 21, y + 2, Palette.WHITE);
            if (f.headshot()) rect(ctx, x + kw + 12, y + 1, 3, 3, Palette.RED);
            y += 14;
            shown++;
        }
    }

    private void syncFeed(List<HudPayload.Feed> incoming) {
        if (incoming.isEmpty()) {
            if (ClientGameState.localTicks % 40 == 0) feedViews.clear();
            return;
        }
        HudPayload.Feed head = incoming.get(0);
        String headKey = head.killer() + "|" + head.victim() + "|" + head.weapon();
        if (!headKey.equals(lastFeedHead)) {
            lastFeedHead = headKey;
            feedViews.add(0, new FeedView(head, (int) ClientGameState.localTicks));
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null && head.killer().equals(mc.player.getGameProfile().getName())) {
                killPopupTicks = 60;
                killPopupVictim = head.victim();
                killPopupWeapon = head.weapon();
            }
        }
        while (feedViews.size() > 8) feedViews.remove(feedViews.size() - 1);
    }

    private void drawKillPopup(DrawContext ctx, MinecraftClient mc) {
        if (killPopupTicks <= 0) return;
        killPopupTicks--;
        int pulse = (int) (Math.sin(ClientGameState.localTicks * 0.35) * 2);
        float cx = 640;
        float y = 560 + pulse;
        rect(ctx, cx - 100, y - 8, 200, 44, Palette.panel(150));
        float sx = cx - 100;
        rect(ctx, sx, y, 20, 14, Palette.WHITE);
        rect(ctx, sx + 3, y + 14, 14, 4, Palette.WHITE);
        rect(ctx, sx + 5, y + 4, 4, 4, Palette.DARK);
        rect(ctx, sx + 11, y + 4, 4, 4, Palette.DARK);
        rect(ctx, sx + 7, y + 10, 6, 2, Palette.DARK);
        text(ctx, "YOU KILLED", cx - 62, y, 0xFFBBBBBB);
        text(ctx, trim(killPopupVictim, 16), cx - 62, y + 11, Palette.WHITE);
        text(ctx, killPopupWeapon.toUpperCase(), cx - 62, y + 22, Palette.YELLOW);
    }

    // ------------------------------------------------------------------ TAB board

    /**
     * The permanent score strip: both squads' heads flush to the top edge with the
     * scores either side of the round clock. Visible in every live frame of the
     * footage; Tab adds the roster on top of it.
     */
    private void drawTabStrip(DrawContext ctx, HudPayload h) {
        if (h == null) return;
        float head = 34;
        float gap = 2;
        float blockW = 6 * head + 5 * gap;
        float top = 4;
        float cx = 640;
        float scoreW = 30;
        float timerW = 124;
        float leftHeads = cx - timerW / 2f - 10 - scoreW - 10 - blockW;
        float rightHeads = cx + timerW / 2f + 10 + scoreW + 10;

        rect(ctx, leftHeads - 3, 0, blockW + 6, head + 6, 0x99000000);
        rect(ctx, rightHeads - 3, 0, blockW + 6, head + 6, 0x99000000);
        for (int i = 0; i < 6; i++) {
            float ax = leftHeads + i * (head + gap);
            float bx = rightHeads + i * (head + gap);
            drawTabHead(ctx, h.alphaRows(), i, ax, top, head);
            drawTabHead(ctx, h.bravoRows(), i, bx, top, head);
        }

        rect(ctx, leftHeads + blockW + 10, top, scoreW, head, 0xCC0A0A0A);
        rect(ctx, cx + timerW / 2f + 10, top, scoreW, head, 0xCC0A0A0A);
        textScaledCentered(ctx, String.valueOf(h.alphaScore()), leftHeads + blockW + 10 + scoreW / 2f,
                top + 9, Palette.BLUE, 2.2f);
        textScaledCentered(ctx, String.valueOf(h.bravoScore()), cx + timerW / 2f + 10 + scoreW / 2f,
                top + 9, Palette.RED, 2.2f);

        String time = String.format("%d:%02d", h.timerSeconds() / 60, h.timerSeconds() % 60);
        textOutlined(ctx, time, cx, top + 4, h.timerSeconds() < 15 ? Palette.RED : Palette.WHITE, 2.6f);
    }

    /** The Tab overlay: the detailed roster under the strip. */
    private void drawTabRoster(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        if (h == null) return;
        float head = 34;
        float w = 776;
        float x = 640 - w / 2f;
        float y = head + 40;
        int header = 22;
        int rowH = 26;
        rect(ctx, x, y, w, header + 60 + rowH * 6 + 8, 0xB0000000);
        rect(ctx, x, y, w, header, 0xE01C1C1C);
        text(ctx, "NAME", x + 44, y + 7, 0xFFB8BE5A);
        text(ctx, "KDA", x + 176, y + 7, 0xFFB8BE5A);
        text(ctx, "SCORE", x + 256, y + 7, 0xFFB8BE5A);
        text(ctx, "PING", x + 322, y + 7, 0xFFB8BE5A);
        text(ctx, "NAME", x + 436, y + 7, 0xFFB8BE5A);
        text(ctx, "KDA", x + 568, y + 7, 0xFFB8BE5A);
        text(ctx, "SCORE", x + 648, y + 7, 0xFFB8BE5A);
        text(ctx, "PING", x + 714, y + 7, 0xFFB8BE5A);

        drawTabColumn(ctx, x + 4, y + header, h.alphaRows(), Palette.BLUE, h.alphaAlive());
        drawTabColumn(ctx, x + w / 2f + 4, y + header, h.bravoRows(), Palette.RED, h.bravoAlive());
    }

    private void drawTabHead(DrawContext ctx, List<HudPayload.Row> rows, int i, float x, float y, float size) {
        if (i < rows.size()) {
            face(ctx, rows.get(i).name(), x, y, size);
            if (!rows.get(i).alive()) rect(ctx, x, y, size, size, 0xAA101010);
        } else {
            rect(ctx, x, y, size, size, 0x22000000);
        }
    }

    private void drawTabColumn(DrawContext ctx, float x, float y, List<HudPayload.Row> rows, int color, int alive) {
        float cellW = 380;
        rect(ctx, x, y, cellW, 60, Palette.withAlpha(color, 45));
        textScaled(ctx, alive + " ALIVE", x + 10, y + 8, Palette.WHITE, 1.0f);
        textScaled(ctx, "ROUND " + currentRound(), x + 10, y + 22, Palette.withAlpha(0xFFFFFF, 180), 1.0f);
        for (int i = 0; i < 6; i++) {
            float ry = y + 60 + i * 26;
            if (i % 2 == 0) rect(ctx, x, ry, cellW, 26, 0x22FFFFFF);
            if (i >= rows.size()) continue;
            HudPayload.Row r = rows.get(i);
            face(ctx, r.name(), x + 6, ry + 2, 20);
            if (!r.alive()) rect(ctx, x + 6, ry + 2, 20, 20, 0xAA101010);
            text(ctx, r.name(), x + 32, ry + 7, r.me() ? Palette.YELLOW : Palette.WHITE);
            text(ctx, r.kda(), x + 176, ry + 7, Palette.WHITE);
            text(ctx, String.valueOf(r.score()), x + 256, ry + 7, Palette.YELLOW);
            int ping = r.ping();
            text(ctx, ping + "ms", x + 322, ry + 7, ping > 120 ? Palette.RED : Palette.GREEN);
        }
    }

    private void drawTeamColumn(DrawContext ctx, float x, float y, List<HudPayload.Row> rows, int color, String label,
                                int score, int alive, String glyph) {
        float cellW = 380;
        rect(ctx, x, y, cellW, 68, Palette.withAlpha(color, 40));
        rect(ctx, x, y, 68, 68, Palette.withAlpha(color, 200));
        if ("castle".equals(glyph)) {
            rect(ctx, x + 20, y + 16, 28, 22, Palette.WHITE);
            rect(ctx, x + 24, y + 11, 5, 6, Palette.WHITE);
            rect(ctx, x + 32, y + 11, 5, 6, Palette.WHITE);
            rect(ctx, x + 40, y + 11, 5, 6, Palette.WHITE);
            rect(ctx, x + 31, y + 28, 7, 10, Palette.withAlpha(color, 255));
        } else {
            rect(ctx, x + 32, y + 10, 5, 28, Palette.WHITE);
            rect(ctx, x + 25, y + 32, 19, 5, Palette.WHITE);
            rect(ctx, x + 30, y + 37, 9, 9, Palette.WHITE);
        }
        textScaled(ctx, String.valueOf(score), x + 42, y + 44, Palette.WHITE, 1.6f);
        textScaled(ctx, label, x + 78, y + 8, Palette.WHITE, 1.0f);
        textScaled(ctx, alive + " ALIVE", x + 78, y + 22, Palette.withAlpha(0xFFFFFF, 200), 0.9f);
        textScaled(ctx, "ROUND " + currentRound(), x + 78, y + 36, Palette.withAlpha(0xFFFFFF, 160), 0.9f);

        for (int i = 0; i < 6; i++) {
            float ry = y + 68 + i * 38;
            if (i % 2 == 0) rect(ctx, x, ry, cellW, 38, 0x22FFFFFF);
            if (i >= rows.size()) continue;
            HudPayload.Row r = rows.get(i);
            face(ctx, r.name(), x + 8, ry + 5, 28);
            if (!r.alive()) rect(ctx, x + 8, ry + 5, 28, 28, 0xAA101010);
            text(ctx, r.name(), x + 44, ry + 8, r.me() ? Palette.YELLOW : Palette.WHITE);
            if (r.bot()) text(ctx, "BOT", x + 44, ry + 19, 0xFF7A7A7A);
            text(ctx, r.kda(), x + 176, ry + 14, Palette.WHITE);
            text(ctx, String.valueOf(r.score()), x + 260, ry + 14, Palette.YELLOW);
            int ping = r.ping();
            text(ctx, ping + "ms", x + 326, ry + 14, ping > 120 ? Palette.RED : Palette.GREEN);
        }
    }

    private static String humanise(String reason) {
        return switch (reason) {
            case "TEAM ELIMINATED" -> "Enemies Eliminated";
            case "TIME EXPIRED" -> "Time Expired";
            case "HOSTAGE RESCUED" -> "Hostage Rescued";
            case "HOSTAGE EXTRACTED" -> "Hostage Extracted";
            default -> reason;
        };
    }

    private int currentRound() {
        return ClientGameState.hud == null ? 1 : ClientGameState.hud.round();
    }

    // ------------------------------------------------------------------ cards

    private void drawQueueCard(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        int count = h == null ? 0 : h.alphaRows().size() + h.bravoRows().size();
        float cw = 640;
        float ch = 330;
        float x = 640 - cw / 2f;
        float y = 150;
        rect(ctx, 0, 0, W, H, 0xB0000000);
        panel(ctx, x, y, cw, ch, 235);
        rect(ctx, x, y, cw, 4, Palette.BLUE);
        textScaledCentered(ctx, "MATCHMAKING", 640, y + 26, Palette.WHITE, 2.2f);
        textCentered(ctx, "6 v 6  ·  HOSTAGE RESCUE  ·  BEST OF THREE", 640, y + 60,
                Palette.withAlpha(0xFFFFFF, 190));
        textScaledCentered(ctx, count + "/12", 640, y + 92, Palette.CYAN, 3.0f);
        textCentered(ctx, "PLAYERS IN QUEUE", 640, y + 150, Palette.withAlpha(0xFFFFFF, 150));

        float p = Math.min(1f, count / 12f);
        rect(ctx, x + 80, y + 170, cw - 160, 10, 0xFF202020);
        rect(ctx, x + 80, y + 170, (cw - 160) * p, 10, Palette.BLUE);

        text(ctx, "WAITING FOR PLAYERS...", x + 80, y + 200, Palette.YELLOW);
        text(ctx, "/fps solo   -   fill every seat with a bot and start", x + 80, y + 222, 0xFF9A9A9A);
        text(ctx, "/fps start  -   build the arena and start now", x + 80, y + 238, 0xFF9A9A9A);
        text(ctx, "/fps join   -   re-queue after a match", x + 80, y + 254, 0xFF9A9A9A);
        text(ctx, "R reload   G drone   TAB scoreboard   SHIFT aim", x + 80, y + 282, 0xFF7A7A7A);
    }

    private void drawMatchFound(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        rect(ctx, 0, 0, W, H, 0xE8101010);
        int ticks = h == null ? 0 : h.phaseTicks();
        int remaining = Math.max(0, 60 - ticks);
        int digit = Math.max(1, (int) Math.ceil(remaining / 20.0));
        float jitter = (ticks / 3) % 2 == 0 ? -2 : 2;
        textOutlined(ctx, "MATCH FOUND", 640 + jitter, 200, Palette.CYAN, 4.0f);
        textScaledCentered(ctx, String.valueOf(digit), 640 - jitter, 280, Palette.WHITE, 6.0f);
        float barW = 420 * Math.min(1f, ticks / 20f);
        rect(ctx, 640 - barW / 2, 180, barW, 6, Palette.CYAN);
        rect(ctx, 640 - barW / 2, 430, barW, 6, Palette.CYAN);
        textCentered(ctx, "CHALET  ·  HOSTAGE RESCUE", 640, 448, Palette.withAlpha(0xFFFFFF, 190));
    }

    private void drawMapIntro(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        int ticks = h == null ? 0 : h.phaseTicks();
        // The card peels up during the last second to reveal the squad on the pads.
        float peel = Math.max(0f, Math.min(1f, (ticks - 45) / 25f));
        rect(ctx, 0, 0, W, H, ((int) ((1f - peel) * 0xD0)) << 24 | 0x101010);
        float t = Math.min(1f, ticks / 16f);
        float s = ClientGameState.easeOutBack(t);
        float cw = 900 * s;
        float ch = 420 * s;
        float x = 640 - cw / 2f;
        float y = 150;
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(0, -peel * 560f, 0);
        panel(ctx, x, y, cw, ch, 240);
        rect(ctx, x, y, cw, 5, 0xFFE8A13A);
        textScaledCentered(ctx, h == null ? "CHALET" : h.mapName(), 640, y + 28, 0xFFE8A13A, 3.2f);
        textCentered(ctx, h == null ? "HOSTAGE RESCUE" : h.mode(), 640, y + 72, Palette.WHITE);

        float barY = y + 120;
        rect(ctx, 640 - 320, barY, 320, 40, Palette.BLUE);
        rect(ctx, 640, barY, 320, 40, Palette.RED);
        textScaledCentered(ctx, "ATTACKERS", 480, barY + 12, Palette.DARK, 1.4f);
        textScaledCentered(ctx, "DEFENDERS", 800, barY + 12, Palette.DARK, 1.4f);
        textCentered(ctx, "FIRST TO 2 ROUNDS  ·  3:00 ROUND CLOCK  ·  NO RESPAWN", 640, barY + 54,
                Palette.withAlpha(0xFFFFFF, 190));

        drawSquadRow(ctx, h == null ? List.of() : h.alphaRows(), 640 - 320, barY + 84, Palette.BLUE);
        drawSquadRow(ctx, h == null ? List.of() : h.bravoRows(), 640, barY + 84, Palette.RED);
        textCentered(ctx, "RESCUE THE HOSTAGE  OR  ELIMINATE THE ATTACKERS", 640, y + 380,
                Palette.withAlpha(0xFFFFFF, 200));
        m.pop();
    }

    private void drawSquadRow(DrawContext ctx, List<HudPayload.Row> rows, float x, float y, int color) {
        for (int i = 0; i < 6; i++) {
            float fx = x + i * 54;
            if (i < rows.size()) {
                face(ctx, rows.get(i).name(), fx, y, 48);
                textCentered(ctx, trim(rows.get(i).name(), 9), fx + 24, y + 52, Palette.WHITE);
            } else {
                rect(ctx, fx, y, 48, 48, Palette.withAlpha(color, 90));
            }
        }
    }

    private void drawRoundEnd(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        int ticks = h.phaseTicks();
        float t = Math.min(1f, ticks / 16f);
        float s = ClientGameState.easeOutBack(t);
        boolean won = h.iWon();
        int color = won ? Palette.GREEN : Palette.RED;
        rect(ctx, 0, 0, W, H, 0x66000000);
        rect(ctx, 0, 286, W, 2, Palette.withAlpha(0xFFFFFF, 120));
        boolean finalKill = ticks < 34 && "TEAM ELIMINATED".equals(h.subtitle());
        textOutlined(ctx, finalKill ? "FINAL KILL" : (won ? "Round Won" : "Round Lost"), 640, 288, color,
                3.2f * s);
        textScaledCentered(ctx, humanise(h.subtitle()), 640, 396, Palette.YELLOW, 2.0f);
        textScaledCentered(ctx, h.alphaScore() + "  -  " + h.bravoScore(), 640, 430, Palette.YELLOW, 1.6f);
        textCentered(ctx, "ROUND " + h.round(), 640, 470, Palette.withAlpha(0xFFFFFF, 170));
    }

    private void drawMatchEnd(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        boolean won = h.iWon();
        List<HudPayload.Row> line = won ? h.alphaRows() : h.bravoRows();
        int teamColor = won ? Palette.BLUE : Palette.RED;
        if (!won) rect(ctx, 0, 0, W, H, 0x44E24B4B);
        int ticks = h.phaseTicks();
        float t = Math.min(1f, ticks / 18f);
        float s = ClientGameState.easeOutBack(t);
        for (int i = 0; i < 6; i++) {
            float fx = 640 - 240 + i * 82;
            float fy = 400;
            if (i < line.size()) {
                face(ctx, line.get(i).name(), fx, fy, 64);
                rect(ctx, fx, fy + 64, 64, 2, teamColor);
                textCentered(ctx, trim(line.get(i).name(), 10), fx + 32, fy + 70, Palette.WHITE);
            }
        }
        textOutlined(ctx, won ? "VICTORY" : "DEFEAT", 640, 240, won ? Palette.WHITE : Palette.RED, 5.0f * s);
        textScaledCentered(ctx, h.alphaScore() + " - " + h.bravoScore(), 640, 330, Palette.YELLOW, 2.4f);
    }

    private void drawCelebration(DrawContext ctx, MinecraftClient mc, HudPayload h) {
        float band = 60;
        rect(ctx, 0, 0, W, band, 0xFF000000);
        rect(ctx, 0, H - band, W, band, 0xFF000000);
        boolean won = h != null && h.iWon();
        textOutlined(ctx, won ? "VICTORY" : "DEFEAT", 640, H - 46, won ? Palette.WHITE : Palette.RED, 2.0f);
        if (h != null) {
            textScaledCentered(ctx, h.alphaScore() + " - " + h.bravoScore(), 640, H - 24, Palette.YELLOW, 1.0f);
        }
    }

    private void drawKillcam(DrawContext ctx, MinecraftClient mc) {
        rect(ctx, 0, 0, W, H, 0x33000000);
        rect(ctx, 0, 0, W, 34, 0xFF000000);
        rect(ctx, 0, H - 34, W, 34, 0xFF000000);
        textOutlined(ctx, "KILLCAM", 640, 6, Palette.RED, 2.6f);
        textCentered(ctx, "Killed by: " + ClientGameState.killcamName, 640, 44, Palette.WHITE);
        float remaining = ClientGameState.killcamTicks / (float) Math.max(1, ClientGameState.killcamTotal);
        rect(ctx, 640 - 120, 60, 240, 3, 0xFF303030);
        rect(ctx, 640 - 120, 60, 240 * remaining, 3, Palette.RED);
    }

    private void drawNotifications(DrawContext ctx, MinecraftClient mc) {
        if (ClientGameState.notifyTicks <= 0) return;
        String t = ClientGameState.notifyText;
        int w = mc.textRenderer.getWidth(t) + 34;
        float x = 24;
        float y = 46;
        rect(ctx, x, y, w, 20, Palette.panel(200));
        rect(ctx, x, y, 20, 20, ClientGameState.notifyColor);
        rect(ctx, x + 6, y + 6, 8, 8, Palette.withAlpha(0xFFFFFF, 200));
        text(ctx, t, x + 26, y + 6, Palette.WHITE);
        float life = ClientGameState.notifyTicks / (float) Math.max(1, ClientGameState.notifyTotal);
        rect(ctx, x, y + 20, w * life, 1, ClientGameState.notifyColor);
    }
}
