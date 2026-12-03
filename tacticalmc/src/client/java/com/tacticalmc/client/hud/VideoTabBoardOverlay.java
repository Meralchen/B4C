package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.TabBoard;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.List;
import java.util.UUID;

/**
 * The video's Tab board: one centered roster table under the head strip. Each
 * side gets its own header carrying the side's live round score, then a column
 * header and the six rows of that side.
 *
 * <p>Every number on the board comes from a server packet: the roster, K/D/A,
 * score, ping, alive and hostage-carrier flags from {@code ScoreboardS2CPacket},
 * the round score, round number, map and clock from {@code MatchStateS2CPacket}.
 * Nothing is derived locally except the per-side row order, which
 * {@link TabBoard} already owns, so the board cannot disagree with the HUD.
 *
 * <p>The panel starts below y=58 for the same reason the rest of the HUD does:
 * the live head strip stays visible while TAB is held, and the world is only
 * dimmed, not covered.
 */
@Environment(EnvType.CLIENT)
public final class VideoTabBoardOverlay {
    private static final int PANEL_X = 252;
    private static final int PANEL_Y = 92;
    private static final int PANEL_WIDTH = 776;
    /** Side name, round score and alive count. */
    private static final int SIDE_HEADER_HEIGHT = 40;
    /** PLAYER / K / D / A / SCORE / PING. */
    private static final int COLUMN_HEADER_HEIGHT = 20;
    private static final float ROW_HEIGHT = 34.0F;
    private static final float FACE = 28.0F;
    /** Rows per side, from the data model so the two never drift apart. */
    private static final int ROWS = TabBoard.ROWS_PER_SIDE;
    private static final int SECTION_HEIGHT =
            SIDE_HEADER_HEIGHT + COLUMN_HEADER_HEIGHT + (int) (ROWS * ROW_HEIGHT);
    /** Round, map and clock along the bottom of the panel. */
    private static final int FOOTER_HEIGHT = 30;

    private static final int NAME_X = PANEL_X + 62;
    private static final int K_RIGHT = PANEL_X + 420;
    private static final int D_RIGHT = PANEL_X + 474;
    private static final int A_RIGHT = PANEL_X + 528;
    private static final int SCORE_RIGHT = PANEL_X + 660;
    private static final int PING_RIGHT = PANEL_X + PANEL_WIDTH - 16;
    private static final int PANEL_RIGHT = PANEL_X + PANEL_WIDTH;

    private static final int PANEL_FILL = 0xC40A0E11;
    private static final int TEAM_HEADER_ALPHA = 0xC8;
    private static final int ATTACK_ROW_EVEN = 0x9C234B63;
    private static final int ATTACK_ROW_ODD = 0x96204358;
    private static final int DEFEND_ROW_EVEN = 0x9C55272B;
    private static final int DEFEND_ROW_ODD = 0x964A2226;
    private static final int DEAD_ROW_ALPHA = 0x66;
    private static final int TEXT_ALIVE = 0xFFF0F5F3;
    private static final int TEXT_DEAD = 0xFFAEB8B6;
    private static final int TEXT_MUTED = 0x99D8E1E1;

    public static void register() {
        HudRenderCallback.EVENT.register(VideoTabBoardOverlay::render);
    }

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null
                || !client.options.playerListKey.isPressed()) {
            return;
        }
        ScoreboardS2CPacket board = ClientGameState.scoreboard();
        MatchStateS2CPacket match = ClientGameState.match();
        if (match == null || board == null || !ClientGameState.inMatch()) {
            return;
        }
        UUID self = client.player.getUuid();
        List<TabBoard.Entry> attackers = TabBoard.side(board.rows(), "ALPHA", self);
        List<TabBoard.Entry> defenders = TabBoard.side(board.rows(), "BRAVO", self);

        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            // The reference keeps the world bright through the panel and never
            // covers the head strip, so the scrim starts below the strip.
            kit.rule(0, 58, 1280, 662, 0x4D070A0C);
            int height = SECTION_HEIGHT * 2 + FOOTER_HEIGHT;
            kit.rule(PANEL_X, PANEL_Y, PANEL_WIDTH, height, PANEL_FILL);
            kit.rule(PANEL_X, PANEL_Y, PANEL_WIDTH, 2, 0xCC9FB7BA);
            kit.rule(PANEL_X, PANEL_Y, 1, height, 0x33FFFFFF);
            kit.rule(PANEL_RIGHT - 1, PANEL_Y, 1, height, 0x33FFFFFF);

            int sectionY = PANEL_Y;
            drawSide(kit, client, match, attackers, sectionY, true);
            sectionY += SECTION_HEIGHT;
            drawSide(kit, client, match, defenders, sectionY, false);
            sectionY += SECTION_HEIGHT;
            drawFooter(kit, match, sectionY);
        }
    }

    /** One side: its header, the column labels and the six roster rows. */
    private static void drawSide(TacticalUiKit kit, MinecraftClient client, MatchStateS2CPacket match,
                                 List<TabBoard.Entry> entries, int y, boolean attacking) {
        int teamColour = attacking ? TacticalUiKit.ATTACKERS : TacticalUiKit.DEFENDERS;
        drawSideHeader(kit, match, y, attacking, teamColour);
        int columnY = y + SIDE_HEADER_HEIGHT;
        drawColumnHeader(kit, columnY, teamColour);
        float rowY = columnY + COLUMN_HEADER_HEIGHT;
        for (int index = 0; index < ROWS; index++) {
            TabBoard.Entry entry = index < entries.size() ? entries.get(index) : null;
            drawRow(kit, client, entry, index, attacking, teamColour, rowY + index * ROW_HEIGHT);
        }
    }

    /**
     * Side name, alive count and that side's round score. The score is the
     * match packet's own number for this side, so the two headers read like the
     * HUD's score line instead of repeating a total.
     */
    private static void drawSideHeader(TacticalUiKit kit, MatchStateS2CPacket match, int y,
                                       boolean attacking, int teamColour) {
        kit.rule(PANEL_X, y, PANEL_WIDTH, SIDE_HEADER_HEIGHT,
                TacticalUiKit.withAlpha(teamColour, TEAM_HEADER_ALPHA / 255.0F));
        kit.rule(PANEL_X, y, PANEL_WIDTH, 3, teamColour);
        kit.rule(PANEL_X, y + SIDE_HEADER_HEIGHT - 1, PANEL_WIDTH, 1, 0x55FFFFFF);

        drawTeamBadge(kit, PANEL_X + 16, y + 7, attacking, teamColour);
        String side = attacking ? "ATTACKERS" : "DEFENDERS";
        kit.text(side, PANEL_X + 54, y + 9, TacticalUiKit.FONT_VIDEO_SECTION, 0xFFFFFFFF);
        String alive = (attacking ? match.aliveAttackers() : match.aliveDefenders()) + " ALIVE";
        kit.text(alive, PANEL_X + 54 + kit.textWidth(side, TacticalUiKit.FONT_VIDEO_SECTION) + 16,
                y + 13, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);

        String score = Integer.toString(Math.max(0, attacking ? match.attackerScore() : match.defenderScore()));
        kit.textRight(score, PANEL_RIGHT - 16, y + 6, TacticalUiKit.FONT_VIDEO_NUMBER, 0xFFFFFFFF);
        // "ROUNDS" sits at the score's left edge so the number keeps a fixed
        // right margin whatever its width.
        float scoreLeft = (PANEL_RIGHT - 16) - kit.textWidth(score, TacticalUiKit.FONT_VIDEO_NUMBER) - 12;
        kit.textRight("ROUNDS", scoreLeft, y + 16, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
    }

    private static void drawColumnHeader(TacticalUiKit kit, int y, int teamColour) {
        kit.rule(PANEL_X, y, PANEL_WIDTH, COLUMN_HEADER_HEIGHT, 0xCC12171A);
        kit.rule(PANEL_X, y, 3, COLUMN_HEADER_HEIGHT, teamColour);
        kit.rule(PANEL_X, y + COLUMN_HEADER_HEIGHT - 1, PANEL_WIDTH, 1, 0x44FFFFFF);
        float labelY = y + 3;
        kit.text("PLAYER", NAME_X, labelY, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
        kit.textRight("K", K_RIGHT, labelY, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
        kit.textRight("D", D_RIGHT, labelY, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
        kit.textRight("A", A_RIGHT, labelY, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
        kit.textRight("SCORE", SCORE_RIGHT, labelY, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
        kit.textRight("PING", PING_RIGHT, labelY, TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
    }

    private static void drawRow(TacticalUiKit kit, MinecraftClient client, TabBoard.Entry entry,
                                int index, boolean attacking, int teamColour, float y) {
        int fill = attacking
                ? (index % 2 == 0 ? ATTACK_ROW_EVEN : ATTACK_ROW_ODD)
                : (index % 2 == 0 ? DEFEND_ROW_EVEN : DEFEND_ROW_ODD);
        boolean dead = entry != null && !entry.alive();
        int rowFill = dead ? TacticalUiKit.withAlpha(fill, DEAD_ROW_ALPHA / 255.0F) : fill;
        kit.rule(PANEL_X, y, PANEL_WIDTH, ROW_HEIGHT - 1, rowFill);
        kit.rule(PANEL_X, y, 4, ROW_HEIGHT - 1, dead
                ? TacticalUiKit.withAlpha(teamColour, 0.45F) : teamColour);
        kit.rule(PANEL_X, y + ROW_HEIGHT - 1, PANEL_WIDTH, 1, 0x22FFFFFF);
        if (entry == null) {
            // The painted row carries the side; an empty slot has no fake player.
            return;
        }
        if (entry.self()) {
            kit.rule(PANEL_X, y, 3, ROW_HEIGHT - 1, 0xFFFFFFFF);
        }

        float faceX = PANEL_X + 16;
        float faceY = y + (ROW_HEIGHT - FACE) / 2.0F;
        kit.rule(faceX, faceY, FACE, FACE, 0xB0080C0E);
        HudFaces.drawFace(kit, client, entry.id(), faceX + 2, faceY + 2, FACE - 4);
        if (dead) {
            // A dead player keeps their face but drops back, so a glance at the
            // board reads who is still in the round.
            kit.rule(faceX, faceY, FACE, FACE, 0x99080C0E);
        }

        int nameColour = !entry.alive() ? TEXT_DEAD
                : (entry.self() ? TacticalUiKit.TEXT : TEXT_ALIVE);
        kit.text(entry.name(), NAME_X, y + 7, TacticalUiKit.FONT_VIDEO_TITLE, nameColour);
        if (entry.carrier()) {
            float chipX = NAME_X + kit.textWidth(entry.name(), TacticalUiKit.FONT_VIDEO_TITLE) + 10;
            kit.text("HOSTAGE", chipX, y + 11, TacticalUiKit.FONT_VIDEO_BODY, TacticalUiKit.ATTACKERS);
        }

        int kdaColour = entry.alive() ? 0xFFE8EFED : 0xFF9AA5A3;
        kit.textRight(Integer.toString(Math.max(0, entry.kills())), K_RIGHT, y + 9,
                TacticalUiKit.FONT_VIDEO_BODY, kdaColour);
        kit.textRight(Integer.toString(Math.max(0, entry.deaths())), D_RIGHT, y + 9,
                TacticalUiKit.FONT_VIDEO_BODY, entry.alive() ? TEXT_DEAD : 0xFF8A9492);
        kit.textRight(Integer.toString(Math.max(0, entry.assists())), A_RIGHT, y + 9,
                TacticalUiKit.FONT_VIDEO_BODY, entry.alive() ? TEXT_DEAD : 0xFF8A9492);
        kit.textRight(entry.scoreText(), SCORE_RIGHT, y + 9, TacticalUiKit.FONT_VIDEO_BODY,
                entry.alive() ? 0xFFFFFFFF : 0xFF9AA5A3);
        kit.textRight(entry.pingText(), PING_RIGHT, y + 9, TacticalUiKit.FONT_VIDEO_BODY,
                entry.pingRed() ? TacticalUiKit.DANGER : 0xFFD8E1E1);
    }

    /** Round, map and clock: the context a roster alone does not carry. */
    private static void drawFooter(TacticalUiKit kit, MatchStateS2CPacket match, int y) {
        kit.rule(PANEL_X, y, PANEL_WIDTH, FOOTER_HEIGHT, 0xC4101416);
        kit.rule(PANEL_X, y, PANEL_WIDTH, 1, 0x55FFFFFF);
        kit.text("ROUND " + Math.max(1, match.round()), PANEL_X + 16, y + 9,
                TacticalUiKit.FONT_VIDEO_BODY, TEXT_MUTED);
        String map = match.mapId() == null || match.mapId().isBlank()
                ? "" : match.mapId().toUpperCase();
        kit.textCentered(map, PANEL_X + PANEL_WIDTH / 2.0F, y + 9,
                TacticalUiKit.FONT_VIDEO_BODY, 0xCCE6EEEB);
        kit.textRight(timer(match.timerSeconds()), PANEL_RIGHT - 16, y + 9,
                TacticalUiKit.FONT_VIDEO_BODY, match.timerSeconds() <= 15
                        ? TacticalUiKit.DANGER : 0xFFE6EEEB);
    }

    /** {@code m:ss}, clamped at zero, the same clock the HUD draws. */
    private static String timer(int seconds) {
        int left = Math.max(0, seconds);
        int minutes = left / 60;
        int rest = left % 60;
        return minutes + ":" + (rest < 10 ? "0" : "") + rest;
    }

    /** The side's mark: upright sword for attackers, tower for defenders. */
    private static void drawTeamBadge(TacticalUiKit kit, float x, float y, boolean attacking, int colour) {
        if (attacking) {
            // Upright sword: blade, tip, crossguard, grip and pommel.
            kit.rule(x + 11, y + 4, 6, 18, 0xFFF4F7F5);
            kit.rule(x + 12, y + 2, 4, 3, 0xFFF4F7F5);
            kit.rule(x + 3, y + 21, 22, 3, 0xFFF4F7F5);
            kit.rule(x + 11, y + 24, 6, 6, colour);
            kit.rule(x + 8, y + 30, 12, 2, 0xFFF4F7F5);
        } else {
            // Tower: three battlements over a wall with a gate.
            kit.rule(x + 3, y + 10, 24, 20, 0xFFF4F7F5);
            kit.rule(x + 3, y + 4, 6, 6, 0xFFF4F7F5);
            kit.rule(x + 12, y + 4, 6, 6, 0xFFF4F7F5);
            kit.rule(x + 21, y + 4, 6, 6, 0xFFF4F7F5);
            kit.rule(x + 12, y + 18, 6, 12, colour);
        }
    }

    private VideoTabBoardOverlay() {
    }
}
