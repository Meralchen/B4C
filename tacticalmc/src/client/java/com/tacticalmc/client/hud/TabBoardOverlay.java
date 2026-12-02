package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.ClientUiSettings;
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
import java.util.UUID;

/**
 * The TAB scoreboard on {@link TacticalUiKit}: the HUD spec's 776 px panel at
 * x=252, y=96 with a 32 px header, a 68 px team card and six 38 px rows per
 * side, 28 px faces, and the NAME / KDA / SCORE / PING columns with a ping above
 * 120 ms in red.
 *
 * <p>Shown while the vanilla player-list key (TAB) is held, and the vanilla list
 * is cancelled by {@code PlayerListHudMixin} so only this panel appears. Rows and
 * ordering come from {@link TabBoard}; the local player's row is highlighted, a
 * dead player is dimmed and the hostage carrier is tagged.
 */
@Environment(EnvType.CLIENT)
public final class TabBoardOverlay {
    private static final int PANEL_X = 252;
    private static final int PANEL_Y = 96;
    private static final int PANEL_WIDTH = 776;
    private static final int HEADER_HEIGHT = 32;
    private static final int CARD_HEIGHT = 68;
    private static final int ROW_HEIGHT = 38;
    private static final int FACE_SIZE = 28;

    private static final int KDA_RIGHT = PANEL_X + PANEL_WIDTH - 200;
    private static final int SCORE_RIGHT = PANEL_X + PANEL_WIDTH - 110;
    private static final int PING_RIGHT = PANEL_X + PANEL_WIDTH - 32;

    /** 32 px header + two (68 px card + six 38 px rows) blocks. */
    public static final int PANEL_HEIGHT = HEADER_HEIGHT
            + 2 * (CARD_HEIGHT + TabBoard.ROWS_PER_SIDE * ROW_HEIGHT);

    public static void register() {
        HudRenderCallback.EVENT.register(TabBoardOverlay::render);
    }

    private static void render(DrawContext context, float tickDelta) {
        if (ClientUiSettings.video()) {
            VideoTabBoardOverlay.render(context, tickDelta);
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        if (!client.options.playerListKey.isPressed()) {
            return;
        }
        MatchStateS2CPacket match = ClientGameState.match();
        ScoreboardS2CPacket board = ClientGameState.scoreboard();
        if (match == null || board == null || !ClientGameState.inMatch()) {
            return;
        }
        UUID self = client.player.getUuid();
        List<TabBoard.Entry> alpha = TabBoard.side(board.rows(), "ALPHA", self);
        List<TabBoard.Entry> bravo = TabBoard.side(board.rows(), "BRAVO", self);

        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            kit.dim(TacticalUiKit.DIM_SCOREBOARD);
            kit.panel(new TacticalUiKit.Rect(PANEL_X, PANEL_Y, PANEL_WIDTH, PANEL_HEIGHT));
            drawHeader(kit, match);

            int y = PANEL_Y + HEADER_HEIGHT;
            y = drawTeam(kit, client, alpha, "ALPHA", "ATTACKERS", TacticalUiKit.ATTACKERS, y);
            drawTeam(kit, client, bravo, "BRAVO", "DEFENDERS", TacticalUiKit.DEFENDERS, y);
        }
    }

    private static void drawHeader(TacticalUiKit kit, MatchStateS2CPacket match) {
        kit.text("SCOREBOARD", PANEL_X + 20, PANEL_Y + 10, TacticalUiKit.FONT_SECTION,
                TacticalUiKit.TEXT);
        String roundText = "ROUND " + match.round() + "  //  "
                + (match.mapId().isBlank() ? "—" : match.mapId().toUpperCase());
        kit.textRight(roundText, PANEL_X + PANEL_WIDTH - 32, PANEL_Y + 12,
                TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_MUTED);
        kit.text("NAME", PANEL_X + 56, PANEL_Y + 20, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        kit.textRight("KDA", KDA_RIGHT, PANEL_Y + 20, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        kit.textRight("SCORE", SCORE_RIGHT, PANEL_Y + 20, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        kit.textRight("PING", PING_RIGHT, PANEL_Y + 20, TacticalUiKit.FONT_BODY, TacticalUiKit.TEXT_DIM);
        kit.divider(PANEL_X + 8, PANEL_Y + HEADER_HEIGHT - 1, PANEL_WIDTH - 16);
    }

    /** A 68 px team card followed by six rows; returns the y for the next block. */
    private static int drawTeam(TacticalUiKit kit, MinecraftClient client, List<TabBoard.Entry> entries,
                                String team, String sideLabel, int colour, int y) {
        TacticalUiKit.Rect card = new TacticalUiKit.Rect(PANEL_X + 8, y, PANEL_WIDTH - 16, CARD_HEIGHT);
        kit.panel(card, TacticalUiKit.mix(0xFF101419, colour, 0.18F), colour, colour);
        kit.text(team, card.x() + 20, card.y() + 14, TacticalUiKit.FONT_TITLE, colour);
        kit.text(sideLabel, card.x() + 20, card.y() + 42, TacticalUiKit.FONT_BODY,
                TacticalUiKit.TEXT_MUTED);
        kit.textRight(Integer.toString(entries.size()), card.right() - 24, card.y() + 18,
                TacticalUiKit.FONT_NUMBER, TacticalUiKit.TEXT);
        kit.textRight("PLAYERS", card.right() - 24, card.y() + 48, TacticalUiKit.FONT_BODY,
                TacticalUiKit.TEXT_DIM);

        int rowY = y + CARD_HEIGHT;
        for (int index = 0; index < TabBoard.ROWS_PER_SIDE; index++) {
            TacticalUiKit.Rect row = new TacticalUiKit.Rect(PANEL_X + 8, rowY, PANEL_WIDTH - 16, ROW_HEIGHT - 2);
            if (index < entries.size()) {
                drawRow(kit, client, entries.get(index), row);
            } else {
                kit.row(row, false);
            }
            rowY += ROW_HEIGHT;
        }
        return rowY;
    }

    private static void drawRow(TacticalUiKit kit, MinecraftClient client, TabBoard.Entry entry,
                                TacticalUiKit.Rect row) {
        kit.row(row, entry.self());
        float faceX = row.x() + 12;
        float faceY = row.y() + 3;
        kit.panel(new TacticalUiKit.Rect(faceX, faceY, FACE_SIZE, FACE_SIZE), 0xFF101419,
                entry.alive() ? TacticalUiKit.BORDER : 0xFF3A2428, 0);
        if (!HudFaces.drawSkin(kit, client, entry.id(), faceX + 2, faceY + 2, FACE_SIZE - 4)) {
            kit.textCentered(entry.name().isBlank() ? "?" : entry.name().substring(0, 1).toUpperCase(),
                    faceX + FACE_SIZE / 2.0F, faceY + 8, TacticalUiKit.FONT_SECTION,
                    entry.alive() ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.TEXT_DIM);
        }

        int nameColour = entry.self() ? TacticalUiKit.TEXT
                : entry.alive() ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.TEXT_DIM;
        kit.text(entry.name(), row.x() + 50, row.y() + 6, TacticalUiKit.FONT_SECTION, nameColour);
        if (entry.carrier()) {
            kit.text("HOSTAGE", row.x() + 50, row.y() + 20, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.SUCCESS);
        } else if (!entry.alive()) {
            kit.text("DEAD", row.x() + 50, row.y() + 20, TacticalUiKit.FONT_BODY,
                    TacticalUiKit.TEXT_DIM);
        }

        kit.textRight(entry.kdaText(), KDA_RIGHT, row.y() + 10, TacticalUiKit.FONT_BODY,
                entry.alive() ? TacticalUiKit.TEXT_MUTED : TacticalUiKit.TEXT_DIM);
        kit.textRight(entry.scoreText(), SCORE_RIGHT, row.y() + 10, TacticalUiKit.FONT_BODY,
                entry.alive() ? TacticalUiKit.TEXT : TacticalUiKit.TEXT_DIM);
        kit.textRight(entry.pingText(), PING_RIGHT, row.y() + 10, TacticalUiKit.FONT_BODY,
                entry.pingRed() ? TacticalUiKit.DANGER : TacticalUiKit.TEXT_DIM);
    }

    private TabBoardOverlay() {
    }
}
