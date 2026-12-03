package com.tacticalmc.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TeamTest {
    @Test
    void seatsAlternateSides() {
        assertEquals(Team.ALPHA, Team.forSeat(0));
        assertEquals(Team.BRAVO, Team.forSeat(1));
        assertEquals(Team.ALPHA, Team.forSeat(2));
        assertEquals(Team.BRAVO, Team.forSeat(3));
        assertEquals(Team.ALPHA, Team.forSeat(12));
    }

    @Test
    void theRoleTravelsWithTheSide() {
        assertEquals("ATTACKERS", Team.forSeat(0).role());
        assertEquals("DEFENDERS", Team.forSeat(1).role());
        assertEquals(Team.forSeat(0), Team.byRole("ATTACKERS"));
        assertEquals(Team.forSeat(1), Team.byRole("DEFENDERS"));
    }
}
