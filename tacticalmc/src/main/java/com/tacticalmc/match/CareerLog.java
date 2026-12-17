package com.tacticalmc.match;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The last ten rounds a player finished, kept in memory on the server. One
 * line per round: date, map, result for that player's team, kills and deaths.
 * The lobby's CAREER panel shows it; nothing is written to disk, so a server
 * restart starts a fresh list.
 */
public final class CareerLog {
    /** One finished round for one player. */
    public record Entry(String date, String map, String result, int kills, int deaths) {
    }

    public static final int LIMIT = 10;
    private static final Map<UUID, Deque<Entry>> LOG = new ConcurrentHashMap<>();

    private CareerLog() {
    }

    /** Records the round that just ended for every seated player. */
    public static void record(RoundController controller) {
        if (controller == null) {
            return;
        }
        Team winner = controller.state().roundWinner();
        String date = LocalDate.now().toString();
        String map = controller.instance().arena().id();
        for (RoundController.Participant participant : controller.participants()) {
            if (participant.team() == null) {
                continue;
            }
            String result = winner == null ? "\u2014"
                    : winner == participant.team() ? "W" : "L";
            Deque<Entry> rounds = LOG.computeIfAbsent(participant.id(),
                    key -> new ArrayDeque<>());
            rounds.addFirst(entry(date, map, winner, participant.team(),
                    participant.roundKills(), participant.roundDeaths()));
            while (rounds.size() > LIMIT) {
                rounds.removeLast();
            }
        }
    }

    /**
     * One line for one player from the kills and deaths of the round that just
     * ended, not the running match totals.
     */
    public static Entry entry(String date, String map, Team winner, Team team, int kills, int deaths) {
        String result = winner == null || team == null ? "\u2014"
                : winner == team ? "W" : "L";
        return new Entry(date, map, result, kills, deaths);
    }

    /** Newest first, at most {@link #LIMIT} rounds. */
    public static List<Entry> entries(UUID playerId) {
        Deque<Entry> rounds = LOG.get(playerId);
        return rounds == null ? List.of() : List.copyOf(rounds);
    }
}
