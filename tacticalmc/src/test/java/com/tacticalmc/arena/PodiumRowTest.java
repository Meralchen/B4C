package com.tacticalmc.arena;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PodiumRowTest {
    @Test
    void theRowIsTheSixSeatCentreInEntitySpace() {
        Arena arena = new Arena("test", "Test", Arena.MODE_HOSTAGE_RESCUE)
                .podium(new ArenaPoint(10, 64, 20));

        Arena.PodiumRow row = arena.podiumRow();

        assertEquals(11.0D, row.centerX(), 0.001D, "six seat centres -1.5..3.5 average 1.0");
        assertEquals(66.0D, row.centerY(), 0.001D, "row feet are two blocks above the podium");
        assertEquals(21.5D, row.centerZ(), 0.001D, "seat entity centre is half a block into the row");
        assertEquals(2.5D, row.halfWidth(), 0.001D, "five blocks between the two end seats");
    }
}
