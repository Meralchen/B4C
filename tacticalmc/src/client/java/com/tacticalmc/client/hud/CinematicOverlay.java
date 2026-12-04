package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.ClientUiSettings;
import com.tacticalmc.hud.KillcamPlayback;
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
    private static final int KILLCAM_BAND = 44;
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
                case "MATCH_END" -> drawMatchEnd(kit, client, match);
                case "CELEBRATION" -> drawCelebration(kit, match);
                default -> {
                }
            }
        }
    }

    private static void drawKillcam(TacticalUiKit kit, KillcamPlayback killcam) {
        boolean video = ClientUiSettings.video();
        int band = video ? 56 : KILLCAM_BAND;
        int accent = video ? 0xFFBDEBDF : TacticalUiKit.DANGER;
        drawBand(kit, 0, band);
        drawBand(kit, TacticalUiKit.CANVAS_HEIGHT - band, band);

        // The footage puts a big white wordmark across the middle of the top band.
        if (video) {
            String wordmark = "KILLCAM";
            int edge = 0xFF0A0E12;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx == 0 && dy == 0) {
                        continue;
                    }
                    kit.textCentered(wordmark, 640 + dx * 2.0F, 12 + dy * 2.0F, 3.6F, edge);
                }
            }
            kit.textCentered(wordmark, 640, 12, 3.6F, TacticalUiKit.TEXT);
        } else {
            kit.text("KILLCAM", 48, 20, TacticalUiKit.FONT_SECTION, TacticalUiKit.TEXT_MUTED);
        }

        // The death plate: a quiet "killed by" over the killer's name in the
        // footage's pink, with the weapon under it.
        float base = TacticalUiKit.CANVAS_HEIGHT - band;
        kit.textCentered("killed by", 640, base + 6.0F, TacticalUiKit.FONT_VIDEO_BODY,
                video ? 0xFFB8C4BE : TacticalUiKit.TEXT_MUTED);
        kit.textCentered(killcam.killerName(), 640, base + 22.0F, TacticalUiKit.FONT_VIDEO_TITLE,
                video ? 0xFFFF7BC8 : TacticalUiKit.DANGER);
        String weapon = KillcamPlayback.weaponLabel(killcam.weaponId());
        if (!weapon.isEmpty()) {
            kit.textCentered(weapon, 640, base + 46.0F,
                    TacticalUiKit.FONT_BODY, video ? 0xCCD3E0DA : TacticalUiKit.TEXT_MUTED);
        }
        if (video) {
            kit.rule(440, TacticalUiKit.CANVAS_HEIGHT - 10, 400, 2, 0x66758B82);
            kit.rule(440, TacticalUiKit.CANVAS_HEIGHT - 10,
                    Math.max(2.0F, 400.0F * killcam.progress()), 2, accent);
        } else {
            kit.bar(new TacticalUiKit.Rect(440, TacticalUiKit.CANVAS_HEIGHT - 6, 400, 2),
                    killcam.progress(), 0x40FFFFFF, TacticalUiKit.DANGER);
        }
        kit.textRight("REPLAY", 1232, video ? 16 : 20, TacticalUiKit.FONT_BODY,
                video ? 0x99D3E0DA : TacticalUiKit.TEXT_DIM);
    }

    private static void drawMatchEnd(TacticalUiKit kit, MinecraftClient client, MatchStateS2CPacket match) {
        String result = PodiumCamera.resultText(match.winnerTeam(), match.team());
        if (result.isEmpty()) {
            return;
        }
        boolean won = "VICTORY".equals(result);
        boolean video = ClientUiSettings.video();
        int colour = won ? (video ? 0xFFBDEBDF : TacticalUiKit.SUCCESS) : TacticalUiKit.DANGER;
        kit.dim(video ? 0x99070B09 : 0x66000000);
        kit.textCentered(result, 640, video ? 220 : 240,
                video ? 5.2F : TacticalUiKit.FONT_DISPLAY, colour);
        if (video) {
            kit.rule(490, 300, 300, 3, 0xFFBDEBDF);
        }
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
        // the vanilla hotbar and hearts, which would bury the result.
        kit.textCentered(result, 640, band - 42.0F, TacticalUiKit.FONT_TITLE, colour);
        kit.textCentered(match.attackerScore() + "  —  " + match.defenderScore(), 640,
                band - 20.0F, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
    }

    /** A full-width black band, wide enough to cover the letterboxed canvas edges. */
    private static void drawBand(TacticalUiKit kit, float y, float height) {
        kit.rule(-160.0F, y, TacticalUiKit.CANVAS_WIDTH + 320.0F, height, 0xFF000000);
    }

    private CinematicOverlay() {
    }
}
