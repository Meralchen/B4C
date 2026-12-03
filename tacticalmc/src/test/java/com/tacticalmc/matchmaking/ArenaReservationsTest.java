package com.tacticalmc.matchmaking;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArenaReservationsTest {
    private final AtomicLong now = new AtomicLong(1_000L);
    private final ArenaReservations reservations = new ArenaReservations(1_000L, 10_000L, now::get);

    @Test
    void aDealtMapIsBusyBeforeAnyClientArrives() {
        reservations.reserveAtDeal(25565, "match-a");
        assertTrue(reservations.isBusy(25565));
        assertEquals("match-a", reservations.busyMatches().get(25565));
    }

    @Test
    void aDealThatNeverStartsFreesItself() {
        reservations.reserveAtDeal(25565, "match-a");
        now.addAndGet(1_001L);
        assertFalse(reservations.isBusy(25565));
        assertTrue(reservations.entries().isEmpty());
    }

    @Test
    void aLiveMatchHoldsMuchLongerThanADeal() {
        reservations.reserveAtDeal(25565, "match-a");
        reservations.confirmLive(25565, "match-a");
        now.addAndGet(9_000L);
        assertTrue(reservations.isBusy(25565));
        now.addAndGet(1_500L);
        assertFalse(reservations.isBusy(25565));
    }

    @Test
    void freeingAPortLetsTheNextGroupIn() {
        reservations.reserveAtDeal(25565, "match-a");
        reservations.release(25565);
        assertFalse(reservations.isBusy(25565));
    }

    @Test
    void onePortDoesNotBlockAnother() {
        reservations.reserveAtDeal(25565, "match-a");
        assertFalse(reservations.isBusy(25570));
    }
}
