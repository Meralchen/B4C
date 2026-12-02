package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.TabBoard;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The video's Tab board: one centered roster table, exactly the reference
 * silhouette. The header is NAME / KDA / SCORE / PING; the first six rows are
 * the blue attacking squad, the next six are the red defending squad. There is
 * no separate heading or team table, and the live HUD strip stays visible
 * behind the panel because the overlay only dims the world.
 */
@Environment(EnvType.CLIENT)
public final class VideoTabBoardOverlay {
    private static final int PANEL_X = 252;
    private static final int PANEL_Y = 96;
    private static final int PANEL_WIDTH = 776;
    private static final int HEADER_HEIGHT = 32;
    private static final int ROW_HEIGHT = 37;
    private static final int ICON_WIDTH = 104;
    private static final int FACE = 24;
    private static final int NAME_X = PANEL_X + ICON_WIDTH + 38;
    private static final int KDA_RIGHT = PANEL_X + 520;
    private static final int SCORE_RIGHT = PANEL_X + 670;
    private static final int PING_RIGHT = PANEL_X + PANEL_WIDTH - 16;

    static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null
                || !client.options.playerListKey.isPressed()) {
            return;
        }
        ScoreboardS2CPacket board = ClientGameState.scoreboard();
        if (ClientGameState.match() == null || board == null) {
            return;
        }
        UUID self = client.player.getUuid();
        List<TabBoard.Entry> attackers = TabBoard.side(board.rows(), "ALPHA", self);
        List<TabBoard.Entry> defenders = TabBoard.side(board.rows(), "BRAVO", self);
        List<TabBoard.Entry> rows = new ArrayList<>(TabBoard.ROWS_PER_SIDE * 2);
        rows.addAll(attackers);
        rows.addAll(defenders);

        try (TacticalUiKit kit = TacticalUiKit.begin(context, context.getScaledWindowWidth(),
                context.getScaledWindowHeight())) {
            // The reference keeps the world bright through the panel and never
            // covers the head strip, so the scrim starts below the strip.
            kit.rule(0, 58, 1280, 662, 0x4D070A0C);
            int height = HEADER_HEIGHT + TabBoard.ROWS_PER_SIDE * 2 * ROW_HEIGHT;
            kit.rule(PANEL_X, PANEL_Y, PANEL_WIDTH, height, 0xB80B0F12);
            kit.rule(PANEL_X, PANEL_Y, PANEL_WIDTH, 2, 0xCC9FB7BA);
            drawHeader(kit);
            for (int index = 0; index < TabBoard.ROWS_PER_SIDE * 2; index++) {
                boolean attacking = index < TabBoard.ROWS_PER_SIDE;
                TabBoard.Entry entry = index < rows.size() ? rows.get(index) : null;
                drawRow(kit, client, entry, index, attacking);
            }
            // One large team mark per side, centred on its six rows, exactly like
            // the reference's icon rail rather than a mark on every row.
            drawRailBadge(kit, true);
            drawRailBadge(kit, false);
        }
    }

    private static void drawHeader(TacticalUiKit kit) {
        // A translucent header row over the roster, not a separate bar.
        kit.rule(PANEL_X, PANEL_Y, PANEL_WIDTH, HEADER_HEIGHT, 0xC415191C);
        kit.rule(PANEL_X, PANEL_Y + HEADER_HEIGHT - 1, PANEL_WIDTH, 1, 0x66FFFFFF);
        kit.text("NAME", NAME_X, PANEL_Y + 5, 2.6F, 0xFFFFFFFF);
        kit.textRight("KDA", KDA_RIGHT, PANEL_Y + 5, 2.6F, 0xFFFFFFFF);
        kit.textRight("SCORE", SCORE_RIGHT, PANEL_Y + 5, 2.6F, 0xFFFFFFFF);
        kit.textRight("PING", PING_RIGHT, PANEL_Y + 5, 2.6F, 0xFFFFFFFF);
    }

    private static void drawRow(TacticalUiKit kit, MinecraftClient client, TabBoard.Entry entry,
                                int index, boolean attacking) {
        int y = PANEL_Y + HEADER_HEIGHT + index * ROW_HEIGHT;
        int teamColour = attacking ? TacticalUiKit.ATTACKERS : TacticalUiKit.DEFENDERS;
        int fill = attacking
                ? (index % 2 == 0 ? 0x9C2A5A76 : 0x9626506A)
                : ((index % 2 == 0 ? 0x9C602D31 : 0x9656292D));
        // The team fill starts after the rail; the rail carries a light team tint,
        // exactly like the reference's icon slot.
        kit.rule(PANEL_X + 4, y, ICON_WIDTH - 4, ROW_HEIGHT - 1,
                TacticalUiKit.withAlpha(teamColour, 0.20F));
        kit.rule(PANEL_X + ICON_WIDTH, y, PANEL_WIDTH - ICON_WIDTH, ROW_HEIGHT - 1, fill);
        kit.rule(PANEL_X, y + ROW_HEIGHT - 1, PANEL_WIDTH, 1, 0x33FFFFFF);
        kit.rule(PANEL_X, y, 4, ROW_HEIGHT - 1, teamColour);
        kit.rule(PANEL_X + ICON_WIDTH - 1, y, 1, ROW_HEIGHT - 1, 0x22FFFFFF);
        if (entry == null) {
            // The painted row carries the side; an empty slot has no fake player.
            return;
        }

        if (entry.self()) {
            kit.rule(PANEL_X + 4, y, 2, ROW_HEIGHT - 1, 0xFFFFFFFF);
        }
        int faceX = PANEL_X + ICON_WIDTH + 6;
        int faceY = y + (ROW_HEIGHT - FACE) / 2;
        kit.rule(faceX, faceY, FACE, FACE, 0xB0080C0E);
        HudFaces.drawFace(kit, client, entry.id(), faceX + 2, faceY + 2, FACE - 4);

        int nameColour = entry.alive() ? (entry.self() ? TacticalUiKit.TEXT : 0xFFF0F5F3)
                : 0xFFAEB8B6;
        kit.text(entry.name(), NAME_X, y + 6, TacticalUiKit.FONT_VIDEO_TITLE, nameColour);

        // Three separately right-aligned numbers, the reference's K/D/A spread.
        int kdaColour = entry.alive() ? 0xFFE8EFED : 0xFF9AA5A3;
        kit.textRight(Integer.toString(Math.max(0, entry.kills())), KDA_RIGHT - 96, y + 10,
                TacticalUiKit.FONT_VIDEO_BODY, kdaColour);
        kit.textRight(Integer.toString(Math.max(0, entry.deaths())), KDA_RIGHT - 48, y + 10,
                TacticalUiKit.FONT_VIDEO_BODY, kdaColour);
        kit.textRight(Integer.toString(Math.max(0, entry.assists())), KDA_RIGHT, y + 10,
                TacticalUiKit.FONT_VIDEO_BODY, kdaColour);
        kit.textRight(entry.scoreText(), SCORE_RIGHT, y + 10, TacticalUiKit.FONT_VIDEO_BODY,
                entry.alive() ? TacticalUiKit.TEXT : 0xFF9AA5A3);
        kit.textRight(entry.pingText(), PING_RIGHT, y + 10, TacticalUiKit.FONT_VIDEO_BODY,
                entry.pingRed() ? TacticalUiKit.DANGER : 0xFFD8E1E1);
    }

    /** The side mark, vertically centred over that half's rows. */
    private static void drawRailBadge(TacticalUiKit kit, boolean attacking) {
        int halfTop = PANEL_Y + HEADER_HEIGHT
                + (attacking ? 0 : TabBoard.ROWS_PER_SIDE * ROW_HEIGHT);
        int centre = halfTop + TabBoard.ROWS_PER_SIDE * ROW_HEIGHT / 2;
        int colour = attacking ? TacticalUiKit.ATTACKERS : TacticalUiKit.DEFENDERS;
        drawTeamBadge(kit, PANEL_X + (ICON_WIDTH - 48) / 2, centre - 19, attacking, colour);
        // The reference carries a second, small round marker two rows lower.
        int dotY = centre + 2 * ROW_HEIGHT;
        kit.rule(PANEL_X + (ICON_WIDTH - 16) / 2.0F, dotY, 16, 16, 0x66FFFFFF);
        kit.rule(PANEL_X + (ICON_WIDTH - 10) / 2.0F, dotY + 3, 10, 10, 0xCC101618);
    }

    /** The large team block in the rail beside each of the two roster halves. */
    private static void drawTeamBadge(TacticalUiKit kit, int x, int y, boolean attacking, int colour) {
        kit.rule(x, y, 48, 2, 0x66FFFFFF);
        if (attacking) {
            // Upright sword: blade, tip, crossguard, grip and pommel.
            kit.rule(x + 21, y + 5, 6, 22, 0xFFF4F7F5);
            kit.rule(x + 22, y + 3, 4, 3, 0xFFF4F7F5);
            kit.rule(x + 13, y + 24, 22, 3, 0xFFF4F7F5);
            kit.rule(x + 21, y + 27, 6, 7, colour);
            kit.rule(x + 18, y + 33, 12, 2, 0xFFF4F7F5);
        } else {
            // Tower: three battlements over a wall with a gate.
            kit.rule(x + 12, y + 10, 24, 23, 0xFFF4F7F5);
            kit.rule(x + 12, y + 5, 6, 6, 0xFFF4F7F5);
            kit.rule(x + 21, y + 5, 6, 6, 0xFFF4F7F5);
            kit.rule(x + 30, y + 5, 6, 6, 0xFFF4F7F5);
            kit.rule(x + 21, y + 19, 6, 14, colour);
        }
    }

    private VideoTabBoardOverlay() {
    }
}
