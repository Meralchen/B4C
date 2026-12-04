package com.tacticalmc.match;

/**
 * The one start gate for a handed-off match. A signed ticket can arrive a tick
 * before its teammate; until both sides have a seated player the match must
 * stay in QUEUE. It must never start (and no caller may cancel it) while one
 * side is still unseated.
 */
public final class MatchStartGate {
    private MatchStartGate() {
    }

    public static boolean canStart(int attackers, int defenders) {
        return MatchState.bothSidesSeated(attackers, defenders);
    }

    public static boolean mustWait(int attackers, int defenders) {
        return !canStart(attackers, defenders);
    }
}
