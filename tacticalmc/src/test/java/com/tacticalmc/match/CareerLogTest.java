package com.tacticalmc.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class CareerLogTest {
    @Test
    void oneEntryCarriesTheResultAndThatRoundsOwnKillsAndDeaths() {
        CareerLog.Entry first = CareerLog.entry("2026-12-17", "chalet", Team.BRAVO, Team.ALPHA, 0, 1);
        CareerLog.Entry second = CareerLog.entry("2026-12-17", "chalet", Team.BRAVO, Team.ALPHA, 2, 0);

        assertEquals("L", first.result());
        assertEquals(0, first.kills());
        assertEquals(1, first.deaths());
        assertEquals("L", second.result());
        assertEquals(2, second.kills());
        assertEquals(0, second.deaths());
        assertNotEquals(first, second, "two rounds of one match keep their own values");
    }

    @Test
    void aWinAndAnUndecidedRoundHaveTheirOwnResultMark() {
        assertEquals("W", CareerLog.entry("2026-12-17", "chalet", Team.ALPHA, Team.ALPHA, 1, 0).result());
        assertEquals("\u2014", CareerLog.entry("2026-12-17", "chalet", null, Team.ALPHA, 0, 0).result());
        assertEquals("\u2014", CareerLog.entry("2026-12-17", "chalet", Team.ALPHA, null, 0, 0).result());
    }
}
