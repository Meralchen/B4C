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
        if (client.options.hudHidden || client.currentScreen != null) {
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
        int band = 56;
        int accent = 0xFFBDEBDF;
        drawBand(kit, 0, band);
        drawBand(kit, TacticalUiKit.CANVAS_HEIGHT - band, band);
        kit.textCentered("KILLED BY " + killcam.killerName().toUpperCase(), 640,
                TacticalUiKit.CANVAS_HEIGHT - band + 10.0F,
                TacticalUiKit.FONT_TITLE, TacticalUiKit.TEXT);
        String weapon = KillcamPlayback.weaponLabel(killcam.weaponId());
        if (!weapon.isEmpty()) {
            kit.textCentered(weapon, 640, TacticalUiKit.CANVAS_HEIGHT - band + 30.0F,
                    TacticalUiKit.FONT_BODY, 0xCCD3E0DA);
        }
        kit.rule(440, TacticalUiKit.CANVAS_HEIGHT - band + 48, 400, 2, 0x66758B82);
        kit.rule(440, TacticalUiKit.CANVAS_HEIGHT - band + 48,
                Math.max(2.0F, 400.0F * killcam.progress()), 2, accent);
        kit.text("KILLCAM", 48, 16, TacticalUiKit.FONT_SECTION, 0xCCBDEBDF);
        kit.textRight("REPLAY", 1232, 16, TacticalUiKit.FONT_BODY, 0x99D3E0DA);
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
