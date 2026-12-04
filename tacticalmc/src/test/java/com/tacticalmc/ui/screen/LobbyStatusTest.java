package com.tacticalmc.ui.screen;

import com.tacticalmc.matchmaking.ClientMatchCache;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LobbyStatusTest {
    @Test
    void twoQueuedPlayersAreShownAgainstTwelveEvenWhenTheStartMinimumIsOne() {
        LobbyStatus.View view = LobbyStatus.of(
                ClientMatchCache.Phase.QUEUED,
                ClientMatchCache.QueueState.WAITING_FOR_PLAYERS,
                2, 1, 1, "", 1);

        assertEquals(2, view.filledSeats(), "the lobby must count both queued players");
        assertEquals(12, view.totalSeats(), "the lobby always advertises twelve seats");
    }

    @Test
    void theCapacityDoesNotChangeWithTheConfiguredMinimum() {
        LobbyStatus.View view = LobbyStatus.of(
                ClientMatchCache.Phase.IDLE,
                ClientMatchCache.QueueState.UNKNOWN,
                0, 0, -1, "", 1);

        assertEquals(0, view.filledSeats());
        assertEquals(12, view.totalSeats());
    }
}
