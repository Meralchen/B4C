package com.tacticalmc.arena;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodiumSeatStageTest {
    @Test
    void everyBuiltSeatEntityStandsOnTheBuiltQuartzStage() {
        Arena arena = new Arena("test", "Test", Arena.MODE_HOSTAGE_RESCUE)
                .podium(new ArenaPoint(10, 64, 20));

        Arena.PodiumStage stage = arena.podiumStage();
        List<ArenaPoint> seats = arena.podiumSeats();

        assertEquals(6, seats.size(), "one built seat for every winner");
        assertEquals(6, seats.stream().distinct().count(), "every winner has their own seat");
        for (ArenaPoint seat : seats) {
            assertTrue(seat.x() >= stage.minX() && seat.x() <= stage.maxX(),
                    "seat x " + seat.x() + " outside quartz stage " + stage);
            assertTrue(seat.z() >= stage.minZ() && seat.z() <= stage.maxZ(),
                    "seat z " + seat.z() + " outside quartz stage " + stage);
            assertEquals(stage.standingY(), seat.y(),
                    "seat entity feet are not on the built quartz floor at " + seat);
            assertTrue(seat.x() > stage.minX() && seat.x() < stage.maxX()
                            && seat.z() > stage.minZ() && seat.z() < stage.maxZ(),
                    "seat has no quartz block beneath it at " + seat);
        }
    }
}
