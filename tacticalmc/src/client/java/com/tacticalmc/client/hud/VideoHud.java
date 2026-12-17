package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.FinalKillBanner;
import com.tacticalmc.hud.HudState;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.hud.RoundEndCard;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * The video-style in-match HUD. It keeps the reference footage's silhouette:
 * heads run edge-to-edge across a narrow top strip, the round clock sits in
 * the middle, the objective is a quiet lower-left card and the kill feed lives
 * under the right side of the strip. The hotbar stays vanilla; this class
 * replaces the hearts and draws its own ten-heart row and crosshair.
 */
@Environment(EnvType.CLIENT)
public final class VideoHud {
    private static final int FACE = 72;
    private static final int FACE_GAP = 2;
    private static final int LEFT_FACE_X = 150;
    private static final int RIGHT_FACE_RIGHT = 1130;
    private static final int SCORE_WIDTH = 46;
    private static final int SCORE_HEIGHT = 52;
    private static final int SCORE_Y = 12;
    private static final int SCORE_LEFT = 528;
    private static final int SCORE_RIGHT = 752;
    private static final int FEED_RIGHT = 1248;
    private static final int FEED_TOP = 98;
    private static final int HEART_X = 460;
    private static final int HEART_Y = 648;
    private static final int HEART_PITCH = 14;
    private static final int HEART_SIZE = 13;
    private static final net.minecraft.util.Identifier ICONS =
            new net.minecraft.util.Identifier("minecraft", "textures/gui/icons.png");

    public static void register() {
        HudRenderCallback.EVENT.register(VideoHud::render);
    }

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null
                && !(client.currentScreen instanceof com.tacticalmc.ui.screen.MatchDeathScreen)) {
            return;
        }
        MatchStateS2CPacket match = ClientGameState.match();
        if (match == null || ClientGameState.cinematicPhase()) {
            return;
        }
        // The footage (0:25) hands the frame to the replay: no head strip, no
        // score, no objective and no round notice, only the scope, the labels
        // and the player's own heart row. Without this the live HUD drew over
        // the killcam bands and its clock covered the KILLCAM label.
        HudState hud = ClientGameState.hud();
        List<ScoreboardS2CPacket.Row> rows = ClientGameState.scoreboard() == null
                ? List.of()
                : ClientGameState.scoreboard().rows();
        List<ScoreboardS2CPacket.Row> alpha = teamRows(rows, "ALPHA");
        List<ScoreboardS2CPacket.Row> bravo = teamRows(rows, "BRAVO");
        KillcamPlayback killcam = Cinematics.killcam();
        if (killcam != null && killcam.active()) {
            // The footage (0:25) hands the frame to the replay: no head strip,
            // no score, no clock over the KILLCAM label, only the scope and
            // the heart row. That also holds when the death ended the round:
            // the strip and the result card return after the replay.
            try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                    context.getScaledWindowHeight())) {
                drawHearts(kit, client);
            }
            return;
        }

        // The footage (2:25) keeps the head strip, the score, the clock and the
        // feed on screen while the result card sits over the world, and it does
        // not dim the scene. Hearts, crosshair and hotbar stay hidden, and the
        // phase keeps the frame through the gap before the FINAL KILL banner.
        if ("ROUND_END".equals(match.phase())) {
            if (cardDelay < 0) {
                // First tick without a replay: the card starts its own clock
                // here, so it never shares the frame with the killcam.
                cardDelay = Math.max(0, hud.roundEndTicks());
            }
            try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                    context.getScaledWindowHeight())) {
                drawStrip(kit, client, match, alpha, bravo);
                drawFeed(kit, hud);
                RoundEndCard.render(new KitPainter(kit),
                        RoundEndCard.forFrame(match, hud, cardDelay));
                FinalKillBanner.render(new KitPainter(kit), FinalKillBanner.forFrame(match, hud));
            }
            return;
        }
        cardDelay = -1;

        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            drawStrip(kit, client, match, alpha, bravo);
            drawObjective(kit, match);
            if (!ClientGameState.resultPhase() && !client.player.isSpectator()) {
                drawCrosshair(kit);
                drawHearts(kit, client);
            }
            // The roster panel owns the middle of the screen while TAB is held;
            // its own rows would otherwise show the feed and banner through the
            // translucent panel.
            if (!client.options.playerListKey.isPressed()) {
                drawFeed(kit, hud);
                // The footage has no in-HUD round banner: the map intro card and
                // the loading screen carry the round number, the live frame only
                // shows the objective line. The unlock notice keeps the centre.
                drawStreak(kit, hud);
                if (hud.hitActive()) {
                    drawHitmarker(kit, hud);
                }
            }
        }
    }

    /** Ticks of ROUND_END the killcam used; -1 while no card has started. */
    private static int cardDelay = -1;

    /**
     * Ticks the round-end card has been on screen, or -1 before its first
     * frame. The card starts on the first frame without a replay: right at
     * ROUND_END tick zero when the killcam already played in LIVE, or after
     * the replay when the death ended the round.
     */
    public static int cardAge(int roundEndTicks) {
        return cardDelay < 0 ? -1 : roundEndTicks - cardDelay;
    }

    /** Bridges the card's pure layout to the game's UI kit. */
    private record KitPainter(TacticalUiKit kit) implements RoundEndCard.Painter {
        @Override
        public void textCentered(String text, float centreX, float y, float scale, int argb) {
            kit.textCentered(text, centreX, y, scale, argb);
        }

        @Override
        public int textWidth(String text, float scale) {
            return kit.textWidth(text, scale);
        }
    }

    private static void drawStrip(TacticalUiKit kit, MinecraftClient client, MatchStateS2CPacket match,
                                  List<ScoreboardS2CPacket.Row> alpha, List<ScoreboardS2CPacket.Row> bravo) {
        // The reference floats the heads straight on the scene: no full-width
        // bar, only a tinted cell behind each head and a small scrim behind the
        // score cluster so the clock stays legible over a bright sky.
        for (int index = 0; index < 6; index++) {
            drawFaceSlot(kit, client, alpha, index, LEFT_FACE_X + index * (FACE + FACE_GAP),
                    0, TacticalUiKit.ATTACKERS);
            drawFaceSlot(kit, client, bravo, index,
                    RIGHT_FACE_RIGHT - FACE - index * (FACE + FACE_GAP), 0,
                    TacticalUiKit.DEFENDERS);
        }
        drawScore(kit, SCORE_LEFT, match.attackerScore());
        drawScore(kit, SCORE_RIGHT, match.defenderScore());
        kit.textCentered(HudState.clockText(match.timerSeconds()), 640, 14, 2.9F,
                match.timerSeconds() <= 15 ? TacticalUiKit.DANGER : TacticalUiKit.TEXT);
        if ("LIVE".equals(match.phase())) {
            drawTeamsAlive(kit, alpha, bravo);
        }
    }

    /**
     * The footage's "5 vs 6" line under the clock: the living players on each
     * side, blue against red, from the same scoreboard rows that fill the head
     * strip. It only shows while the round is live, because alive flags stop
     * meaning anything once the round is decided.
     */
    private static void drawTeamsAlive(TacticalUiKit kit, List<ScoreboardS2CPacket.Row> alpha,
                                       List<ScoreboardS2CPacket.Row> bravo) {
        if (alpha.isEmpty() && bravo.isEmpty()) {
            return;
        }
        String left = Integer.toString(countAlive(alpha));
        String right = Integer.toString(countAlive(bravo));
        String vs = " vs ";
        float scale = 3.6F;
        float width = kit.textWidth(left, scale) + kit.textWidth(vs, scale) + kit.textWidth(right, scale);
        float x = 640.0F - width / 2.0F;
        float y = 98.0F;
        kit.text(left, x, y, scale, TacticalUiKit.ATTACKERS);
        kit.text(vs, x + kit.textWidth(left, scale), y, scale, 0xFFE6EBE8);
        kit.text(right, x + kit.textWidth(left, scale) + kit.textWidth(vs, scale), y, scale,
                TacticalUiKit.DEFENDERS);
    }

    private static int countAlive(List<ScoreboardS2CPacket.Row> rows) {
        int alive = 0;
        for (ScoreboardS2CPacket.Row row : rows) {
            if (row.alive()) {
                alive++;
            }
        }
        return alive;
    }

    /**
     * A tall flat-grey tile with the digit filling it, the reference's score
     * plate. The team colour is carried by the head cells, not the tile.
     */
    private static void drawScore(TacticalUiKit kit, int centre, int score) {
        // The footage's plates are light grey with a dark digit.
        kit.rule(centre - SCORE_WIDTH / 2, SCORE_Y, SCORE_WIDTH, SCORE_HEIGHT, 0xE6DFDFE7);
        kit.textCentered(Integer.toString(score), centre, SCORE_Y + 9, 4.2F, 0xFF1B2124);
    }

    private static void drawFaceSlot(TacticalUiKit kit, MinecraftClient client,
                                     List<ScoreboardS2CPacket.Row> rows, int index,
                                     int x, int y, int teamColor) {
        TacticalUiKit.Rect slot = new TacticalUiKit.Rect(x, y, FACE, FACE);
        kit.rule(slot.x(), slot.y(), slot.width(), slot.height(), 0x331F2528);
        if (index >= rows.size()) {
            kit.textCentered("+", slot.centerX(), slot.y() + 23, TacticalUiKit.FONT_VIDEO_SECTION,
                    0x665E6D73);
            return;
        }
        ScoreboardS2CPacket.Row row = rows.get(index);
        HudFaces.drawFace(kit, client, row.playerId(), slot.x() + 1, slot.y() + 1, FACE - 2);
    }

    /** The spec's four white arms: 3 px thick, 2 px gap, 8 px long. */
    private static void drawCrosshair(TacticalUiKit kit) {
        kit.crosshair(640, 360, 2.0F, 3.0F, 8.0F, 0xE6FFFFFF);
    }

    /**
     * The reference's heart row: ten 9 px hearts on an 8 px pitch at the
     * spec's x=549, y=681, drawn from the player's real health. Absorption
     * hearts follow the row in gold. Vanilla's own row is cancelled during a
     * match, so this is the only heart row on screen.
     */
    private static void drawHearts(TacticalUiKit kit, MinecraftClient client) {
        float health = client.player.getHealth();
        int absorption = Math.round(client.player.getAbsorptionAmount());
        for (int index = 0; index < 10; index++) {
            int x = HEART_X + index * HEART_PITCH;
            kit.sprite(ICONS, new TacticalUiKit.Rect(x, HEART_Y, HEART_SIZE, HEART_SIZE), 16, 0, 256, 256);
            if (health >= index * 2 + 2) {
                kit.sprite(ICONS, new TacticalUiKit.Rect(x, HEART_Y, HEART_SIZE, HEART_SIZE), 52, 0, 256, 256);
            } else if (health >= index * 2 + 1) {
                kit.sprite(ICONS, new TacticalUiKit.Rect(x, HEART_Y, HEART_SIZE, HEART_SIZE), 61, 0, 256, 256);
            }
        }
        for (int index = 0; index < absorption / 2; index++) {
            int x = HEART_X + (10 + index) * HEART_PITCH;
            kit.sprite(ICONS, new TacticalUiKit.Rect(x, HEART_Y, HEART_SIZE, HEART_SIZE), 160, 0, 256, 256);
        }
    }

    /**
     * The reference's objective, exactly as at 2:45: one small line under the
     * head strip, a warning square with "!" then the current goal in white.
     * There is no box in the lower-left corner in the footage.
     */
    private static void drawObjective(TacticalUiKit kit, MatchStateS2CPacket match) {
        String line = HudState.objectiveLine(match, ClientGameState.objective());
        if (line == null || line.isBlank()) {
            return;
        }
        float scale = TacticalUiKit.FONT_VIDEO_BODY;
        float total = 22.0F + kit.textWidth(line, scale);
        float startX = 640.0F - total / 2.0F;
        kit.rule(startX, 70, 14, 14, TacticalUiKit.WARNING);
        kit.text("!", startX + 4.5F, 73, 1.0F, 0xFF101315);
        kit.text(line, startX + 22, 70, scale, TacticalUiKit.TEXT);
    }

    private static void drawFeed(TacticalUiKit kit, HudState hud) {
        int y = FEED_TOP;
        for (HudState.FeedLine line : hud.feed()) {
            float alpha = 1.0F - Math.max(0.0F,
                    (line.ageTicks() - HudState.FEED_LIFETIME_TICKS * 0.7F)
                            / (HudState.FEED_LIFETIME_TICKS * 0.3F));
            float killerWidth = kit.textWidth(line.killer(), TacticalUiKit.FONT_VIDEO_BODY) + 12;
            float victimWidth = kit.textWidth(line.victim(), TacticalUiKit.FONT_VIDEO_BODY) + 12;
            float iconWidth = 24;
            float x = FEED_RIGHT - killerWidth - iconWidth - victimWidth;

            kit.rule(x, y - 3, killerWidth, 15,
                    TacticalUiKit.withAlpha(teamPlate(line.killerTeam(), true), alpha));
            kit.text(line.killer(), x + 6, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.withAlpha(TacticalUiKit.TEXT, alpha));
            x += killerWidth;
            drawWeaponGlyph(kit, x + 5, y + 1, line.headshot(), alpha);
            x += iconWidth;
            kit.rule(x, y - 3, victimWidth, 15,
                    TacticalUiKit.withAlpha(teamPlate(line.victimTeam(), false), alpha));
            kit.text(line.victim(), x + 6, y, TacticalUiKit.FONT_VIDEO_BODY,
                    TacticalUiKit.withAlpha(TacticalUiKit.TEXT, alpha));
            y += 18;
        }
    }

    private static int teamPlate(String team, boolean killer) {
        if ("ALPHA".equalsIgnoreCase(team)) {
            return killer ? 0xE02C6684 : 0xE0285D79;
        }
        if ("BRAVO".equalsIgnoreCase(team)) {
            return killer ? 0xE06A3034 : 0xE0602A2E;
        }
        return 0xE025292B;
    }

    /** A compact rifle silhouette between the two name plates. */
    private static void drawWeaponGlyph(TacticalUiKit kit, float x, float y, boolean headshot,
                                        float alpha) {
        int colour = TacticalUiKit.withAlpha(headshot ? TacticalUiKit.WARNING : TacticalUiKit.TEXT,
                alpha);
        kit.rule(x, y + 2, 14, 3, colour);
        kit.rule(x + 11, y + 1, 4, 2, colour);
        kit.rule(x + 3, y + 5, 4, 2, colour);
        kit.rule(x + 4, y + 7, 2, 4, colour);
    }

    private static void drawStreak(TacticalUiKit kit, HudState hud) {
        if (!hud.bannerVisible()) {
            return;
        }
        int color = switch (hud.bannerTier()) {
            case 5 -> TacticalUiKit.WARNING;
            case 3 -> TacticalUiKit.SUCCESS;
            default -> TacticalUiKit.ACCENT;
        };
        float age = Math.max(0, hud.bannerAge()) / (float) HudState.BANNER_LIFETIME_TICKS;
        float alpha = 1.0F - Math.max(0.0F, (age - 0.78F) * 4.0F);
        int text = TacticalUiKit.withAlpha(color, alpha);
        String label = hud.bannerText().toUpperCase();
        float textWidth = kit.textWidth(label, TacticalUiKit.FONT_VIDEO_TITLE);
        float total = 28 + 10 + textWidth;
        float x = 640 - total / 2.0F;
        // The reference unlock notice is an icon plus a single wordmark, not a
        // boxed card: a small drone glyph sits immediately left of the text.
        drawDroneGlyph(kit, x, 106, text);
        kit.text(label, x + 38, 110, TacticalUiKit.FONT_VIDEO_TITLE, text);
    }

    private static void drawDroneGlyph(TacticalUiKit kit, float x, float y, int colour) {
        kit.rule(x + 8, y + 8, 12, 8, colour);
        kit.rule(x + 10, y + 6, 8, 2, colour);
        kit.rule(x, y + 6, 6, 2, colour);
        kit.rule(x + 22, y + 6, 6, 2, colour);
        kit.rule(x + 2, y + 3, 2, 4, colour);
        kit.rule(x + 24, y + 3, 2, 4, colour);
        kit.rule(x + 11, y + 16, 6, 2, colour);
    }

    private static void drawHitmarker(TacticalUiKit kit, HudState hud) {
        float remaining = 1.0F - Math.min(1.0F, hud.hitAge() / (float) HudState.HIT_LIFETIME_TICKS);
        int color = hud.hitHeadshot() || hud.hitKilled() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT;
        kit.hitmarker(640, 360, 4.0F + remaining * 5.0F, color);
    }

    private static List<ScoreboardS2CPacket.Row> teamRows(List<ScoreboardS2CPacket.Row> rows, String team) {
        List<ScoreboardS2CPacket.Row> result = new ArrayList<>(6);
        for (ScoreboardS2CPacket.Row row : rows) {
            if (team.equalsIgnoreCase(row.team())) {
                result.add(row);
            }
        }
        return result;
    }

    private VideoHud() {
    }
}
