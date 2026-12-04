package com.tacticalmc.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules a match must not break: both sides seated, and the podium plays. */
class MatchStateTest {

    @Test
    void aRoundNeedsASeatOnBothSides() {
        assertTrue(MatchState.bothSidesSeated(1, 1));
        assertTrue(MatchState.bothSidesSeated(2, 3));
        assertFalse(MatchState.bothSidesSeated(0, 1));
        assertFalse(MatchState.bothSidesSeated(1, 0));
        assertFalse(MatchState.bothSidesSeated(0, 0));
    }

    @Test
    void theBriefingWillNotStepIntoLiveWithAnEmptySide() {
        MatchState state = new MatchState();
        state.start("match", "chalet");
        state.advancePhase();   // MATCH_FOUND -> MAP_INTRO
        state.advancePhase();   // MAP_INTRO -> LOADOUT
        assertEquals(MatchPhase.LOADOUT, state.phase());

        state.liveGate(() -> false);
        assertFalse(state.advancePhase());
        assertEquals(MatchPhase.LOADOUT, state.phase());

        state.liveGate(() -> true);
        assertTrue(state.advancePhase());
        assertEquals(MatchPhase.LIVE, state.phase());
    }

    @Test
    void theCelebrationIsTheLongestPostMatchPhase() {
        assertEquals(23 * MatchState.TICKS_PER_SECOND, MatchPhase.CELEBRATION.ticks());
        assertTrue(MatchPhase.CELEBRATION.ticks() > MatchPhase.MATCH_END.ticks());
        assertTrue(MatchPhase.CELEBRATION.ticks() > MatchPhase.ROUND_END.ticks());
    }

    @Test
    void aDecidedMatchPlaysThePodiumBeforeTheQueue() {
        MatchState state = new MatchState();
        state.start("match", "chalet");
        for (int step = 0; step < 3; step++) {
            assertTrue(state.advancePhase());
        }
        assertEquals(MatchPhase.LIVE, state.phase());

        assertTrue(state.endRound(Team.ALPHA, "HOSTAGE RESCUED"));
        assertTrue(state.advancePhase());   // ROUND_END -> LOADOUT
        assertEquals(MatchPhase.LOADOUT, state.phase());
        assertTrue(state.advancePhase());   // LOADOUT -> LIVE
        assertTrue(state.endRound(Team.ALPHA, "HOSTAGE RESCUED"));
        assertNotNull(state.matchWinner());
        assertEquals(2, state.attackerScore());
        assertEquals(0, state.defenderScore());

        assertTrue(state.advancePhase());   // ROUND_END -> MATCH_END
        assertEquals(MatchPhase.MATCH_END, state.phase());
        assertTrue(state.advancePhase());   // MATCH_END -> CELEBRATION
        assertEquals(MatchPhase.CELEBRATION, state.phase());
        assertTrue(state.advancePhase());   // CELEBRATION -> QUEUE
        assertEquals(MatchPhase.QUEUE, state.phase());
    }
}
