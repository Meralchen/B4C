package com.tacticalmc.match;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaPoint;

import java.util.ArrayList;
import java.util.List;

/** The one production path that assigns winners to the six celebration seats. */
public final class PodiumSeating {
    public record Candidate(String name, Team team) {
    }

    public record Seat(String name, ArenaPoint point, boolean nameVisible) {
    }

    private PodiumSeating() {
    }

    public static List<Seat> arrange(Arena.PodiumLayout layout, Team winner,
                                     List<Candidate> candidates) {
        List<Seat> seats = new ArrayList<>();
        int slot = 0;
        for (Candidate candidate : candidates) {
            if (candidate.team() != winner || slot >= layout.seats().size()) {
                continue;
            }
            seats.add(new Seat(candidate.name(), layout.seats().get(lineupSlot(slot++)), true));
        }
        return List.copyOf(seats);
    }

    private static int lineupSlot(int seat) {
        int[] order = {2, 3, 1, 4, 0, 5};
        return order[Math.floorMod(seat, order.length)];
    }
}
