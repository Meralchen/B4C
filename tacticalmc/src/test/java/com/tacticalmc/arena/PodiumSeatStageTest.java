package com.tacticalmc.arena;

import com.tacticalmc.match.PodiumSeating;
import com.tacticalmc.match.PodiumStageBuilder;
import com.tacticalmc.match.Team;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodiumSeatStageTest {
    @Test
    void theProductionBuilderAndSeatingPlaceSixWinnersOnQuartz() {
        Arena arena = new Arena("test", "Test", Arena.MODE_HOSTAGE_RESCUE)
                .podium(new ArenaPoint(10, 64, 20));
        Arena.PodiumLayout layout = arena.podiumLayout();

        Map<PodiumStageBuilder.Position, PodiumStageBuilder.Kind> writes = new LinkedHashMap<>();
        PodiumStageBuilder.build(layout.stage(), writes::put);

        List<PodiumSeating.Candidate> candidates = new ArrayList<>();
        candidates.add(new PodiumSeating.Candidate("PlayerOne", Team.ALPHA));
        for (int i = 0; i < 5; i++) {
            candidates.add(new PodiumSeating.Candidate("AlphaBot" + i, Team.ALPHA));
        }
        for (int i = 0; i < 6; i++) {
            candidates.add(new PodiumSeating.Candidate("BravoBot" + i, Team.BRAVO));
        }
        List<PodiumSeating.Seat> seats = new ArrayList<>();
        List<String> discarded = new ArrayList<>();
        PodiumSeating.dispatch(layout, Team.ALPHA, candidates, new PodiumSeating.Sink() {
            @Override
            public void seat(String name, ArenaPoint point, boolean nameVisible) {
                seats.add(new PodiumSeating.Seat(name, point, nameVisible));
            }

            @Override
            public void discard(String name) {
                discarded.add(name);
            }
        });

        assertEquals(6, seats.size(), "one seat per winning side entity");
        assertEquals(6, seats.stream().map(PodiumSeating.Seat::point).distinct().count(),
                "each winner has a different seat");
        assertEquals(6, discarded.size(), "every losing-side candidate was discarded");
        for (PodiumSeating.Seat seat : seats) {
            assertTrue(seat.nameVisible(), "winner tag must be visible: " + seat.name());
            assertFalse(seat.name().startsWith("BravoBot"), "losing-side bot was staged: " + seat.name());
            PodiumStageBuilder.Position floor = writes.entrySet().stream()
                    .filter(entry -> entry.getValue() == PodiumStageBuilder.Kind.QUARTZ)
                    .map(Map.Entry::getKey)
                    .filter(pos -> pos.x() == seat.point().x() && pos.z() == seat.point().z())
                    .findFirst().orElseThrow();
            assertEquals(floor.y() + 1, seat.point().y(),
                    "seat is not directly above the recorded quartz at " + seat.point());
        }
        assertTrue(discarded.stream().allMatch(name -> name.startsWith("BravoBot")),
                "a winner was discarded: " + discarded);
        ArenaPoint spectator = arena.spectatorPoint();
        assertTrue(spectator.x() < layout.stage().minX() || spectator.x() > layout.stage().maxX()
                        || spectator.z() < layout.stage().minZ() || spectator.z() > layout.stage().maxZ(),
                "losing spectators are staged on the quartz footprint: " + spectator);
    }
}
