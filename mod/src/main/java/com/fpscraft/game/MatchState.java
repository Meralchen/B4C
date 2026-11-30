package com.fpscraft.game;

/** The one authoritative match state machine. Ordinals are sent to the HUD. */
public enum MatchState {
    QUEUE,
    MATCH_FOUND,
    MAP_INTRO,
    LOADOUT,
    LIVE,
    ROUND_END,
    MATCH_END,
    CELEBRATION;

    public static MatchState byOrdinal(int i) {
        MatchState[] v = values();
        return i >= 0 && i < v.length ? v[i] : QUEUE;
    }
}
