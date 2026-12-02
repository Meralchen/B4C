package com.tacticalmc.match;

/**
 * The one authoritative match state machine from {@code docs/01-GAME-SPEC.md}:
 *
 * <pre>QUEUE → MATCH_FOUND → MAP_INTRO → LOADOUT → LIVE → ROUND_END
 *                                     ↑                    │
 *                                     └──── next round ─────┤
 *                                                          ↓ (a side has two wins)
 *                                             MATCH_END → CELEBRATION → QUEUE</pre>
 *
 * <p>Durations are the spec's: 3 s to acknowledge the match, 4 s of map intro,
 * 10 s of loadout (every player picks a class and guns, or keeps their last
 * choice when the clock runs out), a 3:00 round, 7 s of round end, 6 s of match
 * end and 23 s of celebration. One instance lives on the server; the id strings are what
 * {@code MatchStateS2CPacket} carries to clients.
 */
public enum MatchPhase {
    /** Waiting for a full queue; no timer. */
    QUEUE("QUEUE", 0),
    /** 3 s: the match is found, clients play the countdown. */
    MATCH_FOUND("MATCH_FOUND", 60),
    /** 4 s: the map intro card. */
    MAP_INTRO("MAP_INTRO", 80),
    /** 10 s: pick a class and guns; the clock runs out into the round. */
    LOADOUT("LOADOUT", 200),
    /** 3:00: the round itself. */
    LIVE("LIVE", 3_600),
    /** 7 s: result over the still-live world. */
    ROUND_END("ROUND_END", 140),
    /** 6 s: VICTORY / DEFEAT. */
    MATCH_END("MATCH_END", 120),
    /** 23 s: podium and orbiting camera. */
    CELEBRATION("CELEBRATION", 460);

    private final String id;
    private final int ticks;

    MatchPhase(String id, int ticks) {
        this.id = id;
        this.ticks = ticks;
    }

    /** Stable id for packets and configs. */
    public String id() {
        return this.id;
    }

    /** Length in ticks, or 0 when the phase waits for an event instead of a timer. */
    public int ticks() {
        return this.ticks;
    }

    public boolean timed() {
        return this.ticks > 0;
    }

    public static MatchPhase byId(String id) {
        if (id != null) {
            String value = id.trim();
            for (MatchPhase phase : values()) {
                if (phase.id.equalsIgnoreCase(value) || phase.name().equalsIgnoreCase(value)) {
                    return phase;
                }
            }
        }
        return QUEUE;
    }
}
