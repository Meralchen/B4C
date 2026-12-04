package com.tacticalmc.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The handoff gate: the first signed client may sit in QUEUE, but neither a
 * start nor a cancel is allowed until a player is seated on both sides.
 */
class MatchStartGateTest {
    @Test
    void oneSignedSideMustWait() {
        assertFalse(MatchStartGate.canStart(1, 0));
        assertTrue(MatchStartGate.mustWait(1, 0));
        assertFalse(MatchStartGate.canStart(0, 1));
        assertTrue(MatchStartGate.mustWait(0, 1));
        assertFalse(MatchStartGate.canStart(0, 0));
    }

    @Test
    void theSecondSignedArrivalOpensTheGate() {
        int attackers = 0;
        int defenders = 0;
        assertTrue(MatchStartGate.mustWait(attackers, defenders));

        attackers++; // first ticket arrives
        assertTrue(MatchStartGate.mustWait(attackers, defenders));

        defenders++; // second ticket arrives
        assertFalse(MatchStartGate.mustWait(attackers, defenders));
        assertTrue(MatchStartGate.canStart(attackers, defenders));
    }
}
