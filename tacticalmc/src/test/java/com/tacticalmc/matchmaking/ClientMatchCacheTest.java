package com.tacticalmc.matchmaking;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientMatchCacheTest {
    private static final String QUEUED = """
            {"type":"queued","playerId":"11111111-1111-1111-1111-111111111111",
             "count":1,"needed":2,"position":1,"timeout":30,
             "state":"WAITING_FOR_PLAYERS","startsIn":-1}""";
    private static final String BUSY = """
            {"type":"queued","playerId":"11111111-1111-1111-1111-111111111111",
             "count":2,"needed":2,"position":1,"timeout":30,
             "state":"SERVER_BUSY","startsIn":-1}""";
    private static final String FOUND = """
            {"type":"match_found","matchId":"match-9","countdown":3,"mapId":"chalet",
             "team":"ATTACKERS","host":"127.0.0.1","port":25565,"token":"token-9",
             "players":[{"name":"PlayerOne","uuid":"11111111-1111-1111-1111-111111111111",
                         "team":"ATTACKERS"}]}""";

    @Test
    void aShortQueueSaysWhyItWaitsInsteadOfCountingDown() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(QUEUED);
        assertEquals(ClientMatchCache.Phase.QUEUED, cache.phase());
        assertEquals(ClientMatchCache.QueueState.WAITING_FOR_PLAYERS, cache.queueState());
    }

    @Test
    void aBusyServerSaysBusy() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(BUSY);
        assertEquals(ClientMatchCache.QueueState.SERVER_BUSY, cache.queueState());
    }

    @Test
    void aFoundMatchKeepsItsTicketAndCountsDown() {
        ClientMatchCache cache = new ClientMatchCache();
        assertTrue(cache.apply(FOUND));
        assertEquals(ClientMatchCache.Phase.MATCH_FOUND, cache.phase());
        assertNotNull(cache.ticket());
        assertEquals("match-9", cache.ticket().matchId());
        assertEquals("ATTACKERS", cache.ticket().team());
    }

    @Test
    void aLateQueueFrameCannotEraseAdealtTicket() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(FOUND);
        cache.markConnectingToMatch();
        assertFalse(cache.apply(QUEUED));
        assertEquals(ClientMatchCache.Phase.CONNECTING_TO_MATCH, cache.phase());
        assertEquals("token-9", cache.pendingTicket().token());
    }

    @Test
    void theTicketLeavesTheCacheExactlyOnce() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(FOUND);
        cache.markConnectingToMatch();
        assertEquals("token-9", cache.nextTicketToSend().token());
        assertNull(cache.nextTicketToSend());
    }

    @Test
    void leavingTheArenaClearsTheMatch() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(FOUND);
        cache.markConnectingToMatch();
        cache.markInMatch();
        cache.onServerDisconnected("closed");
        assertEquals(ClientMatchCache.Phase.IDLE, cache.phase());
        assertNull(cache.ticket());
    }

    @Test
    void peekingAtTheTicketNeverSpendsIt() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(FOUND);
        cache.markConnectingToMatch();
        assertEquals("token-9", cache.pendingTicket().token());
        assertEquals("token-9", cache.pendingTicket().token());
        assertEquals("token-9", cache.nextTicketToSend().token());
        assertNull(cache.pendingTicket());
        assertNull(cache.nextTicketToSend());
    }

    @Test
    void theHandoffSurvivesTheLobbyDisconnectButNotALostSocket() {
        ClientMatchCache handoff = new ClientMatchCache();
        handoff.apply(FOUND);
        handoff.markConnectingToMatch();
        handoff.onServerDisconnected("left the lobby");
        assertNotNull(handoff.ticket());
        assertEquals(ClientMatchCache.Phase.CONNECTING_TO_MATCH, handoff.phase());

        ClientMatchCache lost = new ClientMatchCache();
        lost.apply(FOUND);
        lost.markDisconnected("socket closed");
        assertNull(lost.ticket());
        assertEquals(ClientMatchCache.Phase.DISCONNECTED, lost.phase());
    }

    @Test
    void anUnacknowledgedTicketTimesOutAndCanBeDropped() {
        ClientMatchCache cache = new ClientMatchCache();
        cache.apply(FOUND);
        cache.markConnectingToMatch();
        cache.nextTicketToSend();
        assertTrue(cache.seatTimedOut(0));
        cache.markSeatConfirmed();
        assertFalse(cache.seatTimedOut(0));

        cache.abandonHandoff();
        assertNull(cache.ticket());
        assertFalse(cache.handoffSent());
    }
}
