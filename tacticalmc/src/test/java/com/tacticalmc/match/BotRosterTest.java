package com.tacticalmc.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BotRosterTest {
    @Test
    void fillsOneHumanToFiveBots() {
        assertEquals(5, BotRoster.botsNeeded(1, 0));
        assertEquals(BotRoster.TEAM_SIZE, BotRoster.seats(1, 5));
    }

    @Test
    void fullHumanTeamGetsNoBots() {
        assertEquals(0, BotRoster.botsNeeded(6, 0));
        assertEquals(0, BotRoster.botsNeeded(7, 0));
        assertEquals(6, BotRoster.seats(7, 0));
    }

    @Test
    void deadHumansStillCountAsSeats() {
        // Both entries are match participants: one is alive, one is spectating.
        int humans = 2;
        int bots = BotRoster.botsNeeded(humans, 0);
        assertEquals(4, bots);
        assertEquals(6, BotRoster.seats(humans, bots));
    }

    @Test
    void existingBotsReduceTheNextFill() {
        assertEquals(3, BotRoster.botsNeeded(1, 2));
        assertEquals(0, BotRoster.botsNeeded(1, 5));
        assertEquals(6, BotRoster.seats(1, 5));
    }

    @Test
    void aSideNeverExceedsSixSeats() {
        for (int humans = 0; humans <= 8; humans++) {
            for (int bots = 0; bots <= 8; bots++) {
                int missing = BotRoster.botsNeeded(humans, bots);
                assertEquals(true, BotRoster.seats(humans, bots) <= BotRoster.TEAM_SIZE,
                        "seats exceeded six for humans=" + humans + " bots=" + bots);
                assertEquals(true, missing <= BotRoster.TEAM_SIZE,
                        "fill exceeded six for humans=" + humans + " bots=" + bots);
            }
        }
    }
}
