package com.fpscraft.game;

/** The two sides of a match. ALPHA attacks, BRAVO defends. */
public enum Team {
    ALPHA("ATTACKERS", "ALPHA", 0x3FA9E8),
    BRAVO("DEFENDERS", "BRAVO", 0xE24B4B);

    public final String role;
    public final String tag;
    public final int color;

    Team(String role, String tag, int color) {
        this.role = role;
        this.tag = tag;
        this.color = color;
    }

    public Team enemy() {
        return this == ALPHA ? BRAVO : ALPHA;
    }

    public static Team byOrdinal(int i) {
        Team[] v = values();
        return i >= 0 && i < v.length ? v[i] : ALPHA;
    }
}
