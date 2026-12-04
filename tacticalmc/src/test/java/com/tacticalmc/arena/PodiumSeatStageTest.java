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
        List<PodiumSeating.Seat> seats = PodiumSeating.arrange(layout, Team.ALPHA, candidates);

        assertEquals(6, seats.size(), "one seat per winning side entity");
        assertEquals(6, seats.stream().map(PodiumSeating.Seat::point).distinct().count(),
                "each winner has a different seat");
        for (PodiumSeating.Seat seat : seats) {
            assertTrue(seat.nameVisible(), "winner tag must be visible: " + seat.name());
            assertFalse(seat.name().startsWith("BravoBot"), "losing-side bot was staged: " + seat.name());
            PodiumStageBuilder.Kind below = writes.get(new PodiumStageBuilder.Position(
                    seat.point().x(), layout.stage().floorY(), seat.point().z()));
            assertEquals(PodiumStageBuilder.Kind.QUARTZ, below,
                    "no built quartz block under " + seat.name() + " at " + seat.point());
            assertEquals(layout.stage().standingY(), seat.point().y(),
                    "seat feet are not on the built stage");
        }
        assertTrue(writes.containsValue(PodiumStageBuilder.Kind.QUARTZ),
                "the production builder wrote no quartz");
    }
}
