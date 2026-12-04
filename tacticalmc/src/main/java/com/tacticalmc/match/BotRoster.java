package com.tacticalmc.match;

/**
 * The seat arithmetic for a bot-filled six-a-side round. Human seats include
 * players who have died or are spectating for the rest of the match; a dead
 * human is still a seat and must never be replaced by a seventh body.
 *
 * <p>Kept free of Minecraft classes so the roster invariant has a direct test.
 */
public final class BotRoster {
    /** The one team size the mode, the HUD and the queue all advertise. */
    public static final int TEAM_SIZE = 6;

    private BotRoster() {
    }

    /**
     * Bots to add so a side reaches {@link #TEAM_SIZE} once its humans and bots
     * are counted together. Negative or over-full input never returns a
     * negative count, so a caller cannot remove a human by accident.
     */
    public static int botsNeeded(int humans, int presentBots) {
        int seated = Math.max(0, humans) + Math.max(0, presentBots);
        return Math.max(0, TEAM_SIZE - seated);
    }

    /** Bots to discard before a refill, or to spawn when the side is short. */
    public static Plan plan(int humans, int presentBots) {
        int wanted = botsNeeded(humans, presentBots);
        int overflow = Math.max(0, Math.max(0, humans) + Math.max(0, presentBots) - TEAM_SIZE);
        return new Plan(Math.min(overflow, Math.max(0, presentBots)), wanted);
    }

    /** A refill's three decisions, in the order fillBots applies them. */
    public record Plan(int discard, int spawn) {
    }

    /** Seats a side actually fields after the fill; never more than six. */
    public static int seats(int humans, int presentBots) {
        int seated = Math.max(0, humans) + Math.max(0, presentBots);
        return Math.min(TEAM_SIZE, seated);
    }
}
