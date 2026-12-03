package com.tacticalmc.match;

/**
 * The two sides of a match. {@code ALPHA} attacks, {@code BRAVO} defends, and
 * the roles match the strings the matchmaking coordinator hands out.
 */
public enum Team {
    ALPHA("ATTACKERS", "ALPHA", 0xFF3FA9E8),
    BRAVO("DEFENDERS", "BRAVO", 0xFFE24B4B);

    private final String role;
    private final String tag;
    private final int color;

    Team(String role, String tag, int color) {
        this.role = role;
        this.tag = tag;
        this.color = color;
    }

    /** {@code ATTACKERS} or {@code DEFENDERS}, as used in packets and the queue. */
    public String role() {
        return this.role;
    }

    /** {@code ALPHA} or {@code BRAVO}, as shown on the scoreboard. */
    public String tag() {
        return this.tag;
    }

    /** ARGB colour from the game spec: attackers blue, defenders red. */
    public int color() {
        return this.color;
    }

    public Team enemy() {
        return this == ALPHA ? BRAVO : ALPHA;
    }

    /**
     * The side for a zero-based seat in a match. This is the only rule that
     * decides sides, and the result always travels in the signed ticket claim
     * that the game server reads.
     */
    public static Team forSeat(int seat) {
        return Math.floorMod(seat, 2) == 0 ? ALPHA : BRAVO;
    }

    /** Resolves a coordinator role string; unknown input falls back to attackers. */
    public static Team byRole(String role) {
        if (role != null) {
            String value = role.trim();
            for (Team team : values()) {
                if (team.role.equalsIgnoreCase(value) || team.tag.equalsIgnoreCase(value) || team.name().equalsIgnoreCase(value)) {
                    return team;
                }
            }
        }
        return ALPHA;
    }

    public static Team byOrdinal(int ordinal) {
        Team[] teams = values();
        return ordinal >= 0 && ordinal < teams.length ? teams[ordinal] : ALPHA;
    }
}
