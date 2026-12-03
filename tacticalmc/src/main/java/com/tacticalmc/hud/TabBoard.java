package com.tacticalmc.hud;

import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The TAB scoreboard's data: the two sides from {@code ScoreboardS2CPacket},
 * ordered for display, with the column text and the ping rule the HUD spec
 * gives.
 *
 * <p>Pure Java so the ordering and the 120 ms ping threshold can be checked on
 * a server; the drawing is {@code VideoTabBoardOverlay} on the client. Players are
 * ordered by score, then kills, then name, so a good round moves a player up;
 * the list is capped at the six rows a side that the panel has.
 */
public final class TabBoard {
    /** Ping at or below this is drawn muted; above it is red. */
    public static final int PING_RED_ABOVE = 120;
    /** Rows the panel shows per side. */
    public static final int ROWS_PER_SIDE = 6;

    /** One displayed row. */
    public record Entry(UUID id, String name, String team, int kills, int deaths, int assists,
                        int score, int ping, boolean alive, boolean carrier, boolean self) {
        /** {@code kills/deaths}, the column the Native board has always shown. */
        public String kdaText() {
            return Math.max(0, this.kills) + "/" + Math.max(0, this.deaths);
        }


        public String scoreText() {
            return Integer.toString(this.score);
        }

        /** The ping, or a dash when the server has none for the player (it sends -1). */
        public String pingText() {
            return this.ping < 0 ? "—" : Integer.toString(this.ping);
        }

        public boolean pingRed() {
            return TabBoard.pingRed(this.ping);
        }
    }

    /** One side's rows: score order, capped at six, with the local player flagged. */
    public static List<Entry> side(List<ScoreboardS2CPacket.Row> rows, String team, UUID self) {
        if (rows == null || team == null) {
            return List.of();
        }
        List<ScoreboardS2CPacket.Row> matching = new ArrayList<>();
        for (ScoreboardS2CPacket.Row row : rows) {
            if (row != null && team.equalsIgnoreCase(row.team())) {
                matching.add(row);
            }
        }
        matching.sort(Comparator
                .comparingInt(ScoreboardS2CPacket.Row::score).reversed()
                .thenComparing(Comparator.comparingInt(ScoreboardS2CPacket.Row::kills).reversed())
                .thenComparing(row -> row.name() == null ? "" : row.name()));
        List<Entry> entries = new ArrayList<>(Math.min(ROWS_PER_SIDE, matching.size()));
        for (ScoreboardS2CPacket.Row row : matching) {
            if (entries.size() >= ROWS_PER_SIDE) {
                break;
            }
            entries.add(new Entry(
                    row.playerId(),
                    row.name() == null ? "" : row.name(),
                    row.team(),
                    row.kills(),
                    row.deaths(),
                    row.assists(),
                    row.score(),
                    row.ping(),
                    row.alive(),
                    row.carrier(),
                    self != null && self.equals(row.playerId())));
        }
        return entries;
    }

    public static boolean pingRed(int ping) {
        return ping > PING_RED_ABOVE;
    }

    private TabBoard() {
    }
}
