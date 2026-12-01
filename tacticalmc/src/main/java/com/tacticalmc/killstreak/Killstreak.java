package com.tacticalmc.killstreak;

/**
 * The three rewards a round's kills unlock, cheapest first.
 *
 * <p>The ladder is the one the game spec fixes for the drone — three kills in a
 * round unlock it with `Drone unlocked.` and +50 score — with the two intel and
 * support tiers around it: a UAV at two kills, an airstrike at five. Each is
 * earned once per round and deployed by its owner with {@code G} cycling the
 * ready streaks (the drone keeps the spec's own key).
 */
public enum Killstreak {
    /** Twenty seconds of enemy positions for the owner's side. */
    UAV("uav", "UAV", 2, 400, "UAV ready."),
    /** Eight seconds of a forward camera anchor, once a round. */
    DRONE("drone", "Drone", 3, 160, "Drone unlocked."),
    /** A line of eight explosions across the yard, enemies only. */
    AIRSTRIKE("airstrike", "Airstrike", 5, 0, "Airstrike ready.");

    private final String id;
    private final String display;
    private final int kills;
    private final int durationTicks;
    private final String banner;

    Killstreak(String id, String display, int kills, int durationTicks, String banner) {
        this.id = id;
        this.display = display;
        this.kills = kills;
        this.durationTicks = durationTicks;
        this.banner = banner;
    }

    public String id() {
        return this.id;
    }

    public String display() {
        return this.display;
    }

    /** Kills in a round needed to unlock this streak. */
    public int kills() {
        return this.kills;
    }

    /** How long the deployed effect lasts, or 0 for one-shot streaks. */
    public int durationTicks() {
        return this.durationTicks;
    }

    /** The line the HUD and kill feed show when it unlocks. */
    public String banner() {
        return this.banner;
    }

    public static Killstreak byId(String id) {
        if (id != null) {
            String value = id.trim();
            for (Killstreak streak : values()) {
                if (streak.id.equalsIgnoreCase(value) || streak.name().equalsIgnoreCase(value)) {
                    return streak;
                }
            }
        }
        return null;
    }
}
