package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.matchmaking.ClientReadyMaps;
import com.tacticalmc.hud.PodiumCamera;
import com.tacticalmc.hud.TabBoard;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/**
 * The two cinematic overlays: the killcam's letterbox and killer label while a
 * replay plays, and the end-of-match screen (VICTORY/DEFEAT, scoreline and the
 * winning line-up) with the celebration's 60 px letterbox bands and the result
 * in the top band, clear of the vanilla hotbar.
 *
 * <p>Drawn after the HUD so the bands cover it, and never while a screen is
 * open or the HUD is hidden. The camera itself is moved by {@code CameraMixin}
 * from the same {@link Cinematics}/{@link PodiumCamera} poses.
 */
@Environment(EnvType.CLIENT)
public final class CinematicOverlay {
    /** Killcam bands, thinner than the celebration's, as a replay is still gameplay. */
    private static final float FACE_SIZE = 64.0F;
    private static final float FACE_GAP = 80.0F;

    public static void register() {
        HudRenderCallback.EVENT.register(CinematicOverlay::render);
    }

    private static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null
                && !(client.currentScreen instanceof com.tacticalmc.ui.screen.MatchDeathScreen)) {
            return;
        }
        KillcamPlayback killcam = Cinematics.killcam();
        MatchStateS2CPacket match = ClientGameState.match();
        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            if (killcam != null && killcam.active()) {
                drawKillcam(kit, killcam);
                return;
            }
            if (match == null) {
                return;
            }
            switch (match.phase()) {
                case "MAP_INTRO" -> drawMapIntro(kit, match);
                case "MATCH_END" -> drawMatchEnd(kit, client, match);
                case "CELEBRATION" -> drawCelebration(kit, match);
                default -> {
                }
            }
        }
    }

    /**
     * The map-intro card from the footage and the UI spec: a 900 x 420 brief
     * over the flythrough, naming the map and the hostage objective. It slides
     * up for the first ten ticks, then holds for the rest of MAP_INTRO so the
     * camera move is never accompanied by an unexplained world shot.
     */
    private static void drawMapIntro(TacticalUiKit kit, MatchStateS2CPacket match) {
        int ticks = Cinematics.introCardTicks();
        if (ticks < 0) {
            return;
        }
        float appear = Math.min(1.0F, ticks / 10.0F);
        int y = 150 + Math.round((1.0F - appear) * 26.0F);
        String map = ClientReadyMaps.displayName(match.mapId());
        kit.panel(new TacticalUiKit.Rect(190, y, 900, 420), 0xE6080C10, 0xFFBDEBDF, 3);
        kit.rule(190, y, 900, 4, 0xFFBDEBDF);
        kit.text("OPERATION BRIEF", 226, y + 28, TacticalUiKit.FONT_SECTION, 0xFFBDEBDF);
        kit.textRight("MAP INTRO  //  " + (Math.min(80, ticks) / 20 + 1) + " / 4", 1054, y + 30,
                TacticalUiKit.FONT_BODY, 0x99D3E0DA);
        kit.text(map, 226, y + 62, 3.8F, TacticalUiKit.TEXT);
        kit.text("HOSTAGE RESCUE", 226, y + 112, TacticalUiKit.FONT_TITLE, 0xFFBDEBDF);
        kit.rule(226, y + 142, 828, 1, 0x55758B82);

        kit.text("ATTACKERS", 226, y + 166, TacticalUiKit.FONT_SECTION, 0xFF7FD6E8);
        kit.text("Push the hostage.", 226, y + 190, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT);
        kit.text("Carry them to extraction.", 226, y + 210, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT);
        kit.text("A rescue wins the round.", 226, y + 230, TacticalUiKit.FONT_BODY, 0xCCD3E0DA);

        kit.text("DEFENDERS", 664, y + 166, TacticalUiKit.FONT_SECTION, 0xFFE88C8C);
        kit.text("Hold the hostage.", 664, y + 190, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT);
        kit.text("Deny the carry.", 664, y + 210, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT);
        kit.text("Stop the rescue.", 664, y + 230, TacticalUiKit.FONT_BODY, 0xCCD3E0DA);

        kit.rule(226, y + 276, 828, 1, 0x55758B82);
        kit.text("BRIEF", 226, y + 298, TacticalUiKit.FONT_SECTION, 0x99D3E0DA);
        kit.text("One hostage behind enemy lines. Reach them, lift them, and bring them home.",
                226, y + 322, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT);
        kit.text("Six a side. First to two rounds. No respawns until the next round.",
                226, y + 344, TacticalUiKit.FONT_BODY, 0xCCD3E0DA);
        kit.textRight("6 V 6  //  BEST OF THREE", 1054, y + 372, TacticalUiKit.FONT_SECTION,
                0xFFBDEBDF);
    }

    private static void drawKillcam(TacticalUiKit kit, KillcamPlayback killcam) {
        // The footage (0:25) frames the replay as a scope: thin black bands, the
        // word KILLCAM on the top edge, an octagon reticle with a skull in the
        // middle and the victim's name in red beneath it.
        drawBand(kit, 0, 40);
        drawBand(kit, TacticalUiKit.CANVAS_HEIGHT - 40, 40);
        kit.textCentered("KILLCAM", 640, 2, 3.4F, 0xF2FFFFFF);
        // The footage's ring is a thick dark scope body with a thin metal rim,
        // not a hairline outline over the scene.
        drawScope(kit, 640, 316, 200, 24, 0xF2141018);
        drawScope(kit, 640, 316, 178, 2, 0x99D9E8F0);
        drawSkull(kit, 640, 348);
        String victim = killcam.victimName();
        if (!victim.isEmpty()) {
            kit.textCentered(victim, 640, 540, TacticalUiKit.FONT_VIDEO_TITLE, 0xFFFF5A5A);
        }
        // Name plates for the figures recorded with the track: replaying the
        // camera alone would show the world as it is now, not who stood around
        // the victim when the shot came.
        List<DeathCamRecorder.Figure> figures = DeathCamRecorder.figuresAt(
                DeathCamRecorder.clampTick(killcam.tick()));
        KillcamPlayback.View view = killcam.view();
        if (figures != null && view != null) {
            for (DeathCamRecorder.Figure figure : figures) {
                drawFigureTag(kit, view, figure);
            }
        }
        String killer = Cinematics.killcamKiller().isEmpty()
                ? killcam.killerName() : Cinematics.killcamKiller();
        String weapon = KillcamPlayback.weaponLabel(killcam.weaponId());
        String line = "Killed by: " + (killer.isEmpty() ? "—" : killer);
        kit.textCentered(line, 640, TacticalUiKit.CANVAS_HEIGHT - 34.0F,
                TacticalUiKit.FONT_VIDEO_BODY, 0xFFE6EBE8);
        if (!weapon.isEmpty()) {
            kit.textCentered(weapon, 640, TacticalUiKit.CANVAS_HEIGHT - 18.0F,
                    TacticalUiKit.FONT_BODY, 0xAAD3E0DA);
        }
    }

    /** A recorded figure's name, projected from the replay camera into the frame. */
    private static void drawFigureTag(TacticalUiKit kit, KillcamPlayback.View view,
                                      DeathCamRecorder.Figure figure) {
        double dx = figure.x() - view.x();
        double dy = figure.y() - view.y();
        double dz = figure.z() - view.z();
        double flat = Math.hypot(dx, dz);
        if (flat < 0.5D) {
            return;
        }
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = -Math.toDegrees(Math.atan2(dy, flat));
        double deltaYaw = KillcamPlayback.shortestArc(view.yaw(), (float) yaw);
        double deltaPitch = pitch - view.pitch();
        // Outside the glasses: behind the camera or beyond its cone.
        if (Math.abs(deltaYaw) > 40.0D || Math.abs(deltaPitch) > 28.0D) {
            return;
        }
        double fov = Math.max(30.0D, Math.min(110.0D, CameraProjection.verticalFov()));
        double tanHalf = Math.tan(Math.toRadians(fov / 2.0D));
        float x = (float) (640.0D + Math.tan(Math.toRadians(deltaYaw))
                / (tanHalf * 16.0D / 9.0D) * 640.0D);
        float y = (float) (360.0D - Math.tan(Math.toRadians(deltaPitch)) / tanHalf * 360.0D);
        kit.textCentered(figure.name(), x, y - 22.0F, 1.15F, 0xCCFFFFFF);
    }

    /** Octagon reticle built from horizontal strips, so it needs no line shader. */
    private static void drawScope(TacticalUiKit kit, float cx, float cy, float radius,
                                  int thickness, int colour) {
        float straight = radius * 0.4142F;
        for (float dy = -radius; dy < radius; dy += 2.0F) {
            float outer = Math.abs(dy) <= straight ? radius : radius - (Math.abs(dy) - straight);
            float inner = outer - thickness;
            if (outer <= 0.0F) {
                continue;
            }
            float y = cy + dy;
            if (inner <= 0.0F) {
                kit.rule(cx - outer, y, outer * 2.0F, 2.0F, colour);
                continue;
            }
            kit.rule(cx - outer, y, outer - inner, 2.0F, colour);
            kit.rule(cx + inner, y, outer - inner, 2.0F, colour);
        }
        // Mil-dot crosshair, gap left in the middle for the skull.
        kit.rule(cx - 120, cy - 1, 78, 2, 0xCCE8F0EC);
        kit.rule(cx + 42, cy - 1, 78, 2, 0xCCE8F0EC);
        kit.rule(cx - 1, cy - 120, 2, 78, 0xCCE8F0EC);
        kit.rule(cx - 1, cy + 42, 2, 78, 0xCCE8F0EC);
        for (int index = -2; index <= 2; index++) {
            if (index == 0) {
                continue;
            }
            kit.rule(cx - 130 + index * 60, cy - 5, 2, 10, 0x99E8F0EC);
        }
    }

    /** Block-built skull, 54 px wide, centred on the reticle. */
    private static void drawSkull(TacticalUiKit kit, float cx, float top) {
        int bone = 0xFFE9EDE8;
        int dark = 0xFF14181A;
        kit.rule(cx - 27, top, 54, 40, bone);
        kit.rule(cx - 23, top - 6, 46, 6, bone);
        kit.rule(cx - 16, top + 40, 32, 14, bone);
        kit.rule(cx - 18, top + 12, 12, 12, dark);
        kit.rule(cx + 6, top + 12, 12, 12, dark);
        kit.rule(cx - 3, top + 24, 6, 10, dark);
        kit.rule(cx - 12, top + 46, 4, 8, dark);
        kit.rule(cx - 2, top + 46, 4, 8, dark);
        kit.rule(cx + 8, top + 46, 4, 8, dark);
    }
    private static void drawMatchEnd(TacticalUiKit kit, MinecraftClient client, MatchStateS2CPacket match) {
        String result = PodiumCamera.resultText(match.winnerTeam(), match.team());
        if (result.isEmpty()) {
            return;
        }
        boolean won = "VICTORY".equals(result);
        int colour = won ? 0xFFBDEBDF : TacticalUiKit.DANGER;
        kit.dim(0x99070B09);
        kit.textCentered(result, 640, 220, 5.2F, colour);
        kit.rule(490, 300, 300, 3, 0xFFBDEBDF);
        kit.textCentered(match.attackerScore() + "  —  " + match.defenderScore(), 640, 330,
                TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);

        List<TabBoard.Entry> winners = TabBoard.side(
                ClientGameState.scoreboard() == null ? List.of() : ClientGameState.scoreboard().rows(),
                match.winnerTeam(), client.player.getUuid());
        if (winners.isEmpty()) {
            return;
        }
        float startX = 640.0F - (winners.size() * FACE_GAP - (FACE_GAP - FACE_SIZE)) / 2.0F;
        for (int index = 0; index < winners.size(); index++) {
            TabBoard.Entry winner = winners.get(index);
            float x = startX + index * FACE_GAP;
            kit.panel(new TacticalUiKit.Rect(x, 400, FACE_SIZE, FACE_SIZE), 0xC8101419,
                    "ALPHA".equalsIgnoreCase(winner.team()) ? TacticalUiKit.ATTACKERS : TacticalUiKit.DEFENDERS, 0);
            if (!HudFaces.drawSkin(kit, client, winner.id(), x + 4, 404, FACE_SIZE - 8)) {
                kit.textCentered(winner.name().isBlank() ? "?" : winner.name().substring(0, 1).toUpperCase(),
                        x + FACE_SIZE / 2.0F, 418, TacticalUiKit.FONT_TITLE, TacticalUiKit.TEXT_MUTED);
            }
            kit.textCentered(winner.name(), x + FACE_SIZE / 2.0F, 470, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.TEXT_MUTED);
        }
    }

    private static void drawCelebration(TacticalUiKit kit, MatchStateS2CPacket match) {
        int band = PodiumCamera.bandHeight(Cinematics.podiumTicks(),
                PodiumCamera.CELEBRATION_TICKS, PodiumCamera.MAX_BAND);
        if (band <= 0) {
            return;
        }
        drawBand(kit, 0, band);
        drawBand(kit, TacticalUiKit.CANVAS_HEIGHT - band, band);
        if (band < 44) {
            // The bands are still opening; the result would sit off-screen.
            return;
        }
        String result = PodiumCamera.resultText(match.winnerTeam(), match.team());
        if (result.isEmpty()) {
            return;
        }
        int colour = "VICTORY".equals(result) ? TacticalUiKit.SUCCESS : TacticalUiKit.DANGER;
        // In the top band, where the score strip was: the bottom band is under
        // the vanilla hotbar and hearts, which would bury the result. The score
        // is already on the match-end card that just played; repeating it here
        // only created a second, unreliable line.
        kit.textCentered(result, 640, band - 42.0F, TacticalUiKit.FONT_TITLE, colour);
        if ("VICTORY".equals(result)) {
            drawWinnerNames(kit, match, band);
        }
    }

    /**
     * The six winning seats' names, one per seat, in the bottom band. World name
     * tags are depth-tested and disappear behind the next shoulder on a six-wide
     * row; this caption is the readable record of exactly who is on the stage.
     */
    private static void drawWinnerNames(TacticalUiKit kit, MatchStateS2CPacket match, int band) {
        List<TabBoard.Entry> winners = TabBoard.side(
                ClientGameState.scoreboard() == null ? List.of() : ClientGameState.scoreboard().rows(),
                match.winnerTeam(), null);
        if (winners.size() != 6) {
            return;
        }
        float y = TacticalUiKit.CANVAS_HEIGHT - band + 18.0F;
        for (int index = 0; index < winners.size(); index++) {
            float x = 640.0F + (index - 2.5F) * 190.0F;
            kit.textCentered(winners.get(index).name(), x, y, 1.7F, TacticalUiKit.TEXT);
        }
    }

    /** A full-width black band, wide enough to cover the letterboxed canvas edges. */
    private static void drawBand(TacticalUiKit kit, float y, float height) {
        kit.rule(-160.0F, y, TacticalUiKit.CANVAS_WIDTH + 320.0F, height, 0xFF000000);
    }

    private CinematicOverlay() {
    }
}
