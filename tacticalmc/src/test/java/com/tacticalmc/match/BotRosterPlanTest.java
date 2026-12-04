package com.tacticalmc.match;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BotRosterPlanTest {
    @Test
    void emptySideGetsSixBots() {
        BotRoster.Plan plan = BotRoster.plan(0, 0);
        assertEquals(0, plan.discard());
        assertEquals(6, plan.spawn());
        assertEquals(6, BotRoster.seats(0, plan.spawn()));
    }

    @Test
    void oneHumanGetsFiveBotsAndNeverASeventhBody() {
        BotRoster.Plan plan = BotRoster.plan(1, 0);
        assertEquals(5, plan.spawn());
        assertEquals(6, BotRoster.seats(1, plan.spawn()));
        BotRoster.Plan refill = BotRoster.plan(1, plan.spawn());
        assertEquals(0, refill.spawn());
        assertEquals(0, refill.discard());
    }

    @Test
    void overfullSideDiscardsTheOverflowBeforeSpawning() {
        BotRoster.Plan plan = BotRoster.plan(1, 7);
        assertEquals(2, plan.discard());
        assertEquals(0, plan.spawn());
        BotRoster.Plan next = BotRoster.plan(1, 5);
        assertEquals(0, next.discard());
        assertEquals(0, next.spawn());
    }

    @Test
    void staleBotsAreExactlyTheDiscardCount() {
        BotRoster.Plan plan = BotRoster.plan(2, 8);
        assertEquals(4, plan.discard(), "two humans plus eight bots must return to six seats");
        assertEquals(0, plan.spawn());
    }

    @Test
    void aRoundWhereEveryBotDiesStillRefillsSixNextRound() {
        int humans = 1;
        int livingBots = 5;
        assertEquals(6, BotRoster.seats(humans, livingBots));

        // Round 1: all five bot entities die and fillBots removes them before
        // planning, so the side starts round 2 with zero living bot seats.
        int livingAfterDeaths = 0;
        BotRoster.Plan secondRound = BotRoster.plan(humans, livingAfterDeaths);
        assertEquals(5, secondRound.spawn(), "the dead squad is replaced, not healed");
        assertEquals(6, BotRoster.seats(humans, secondRound.spawn()));

        // Round 2: the same thing happens again; the invariant is not a one-off.
        BotRoster.Plan thirdRound = BotRoster.plan(humans, 0);
        assertEquals(5, thirdRound.spawn());
        assertEquals(6, BotRoster.seats(humans, thirdRound.spawn()));
    }
}
