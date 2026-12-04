package com.tacticalmc.arena;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PodiumRowTest {
    @Test
    void theRowIsTheSixSeatCentreInEntitySpace() {
        Arena arena = new Arena("test", "Test", Arena.MODE_HOSTAGE_RESCUE)
                .podium(new ArenaPoint(10, 64, 20));

        Arena.PodiumRow row = arena.podiumRow();

        assertEquals(12.0D, row.centerX(), 0.001D, "six seat centres -6..9 average 2.0");
        assertEquals(66.0D, row.centerY(), 0.001D, "row feet are two blocks above the podium");
        assertEquals(21.5D, row.centerZ(), 0.001D, "seat entity centre is half a block into the row");
        assertEquals(7.5D, row.halfWidth(), 0.001D, "fifteen blocks between the two end seats");
    }
}
