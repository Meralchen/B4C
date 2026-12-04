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
}
