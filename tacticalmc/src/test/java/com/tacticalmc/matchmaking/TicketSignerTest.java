package com.tacticalmc.matchmaking;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketSignerTest {
    private static final String SECRET = TicketSigner.randomSecret();
    private static final UUID PLAYER = UUID.randomUUID();
    private static final long LATER = System.currentTimeMillis() + 60_000L;

    private static String sign(String secret, UUID player, String team, long expiresAt) {
        return TicketSigner.sign(secret, "match-1", "chalet", player, team, expiresAt, "PlayerOne");
    }

    @Test
    void signedTicketRoundTripsEveryClaim() {
        TicketSigner.Claims claims = TicketSigner.verify(SECRET, sign(SECRET, PLAYER, "ATTACKERS", LATER));
        assertNotNull(claims);
        assertEquals("match-1", claims.matchId());
        assertEquals("chalet", claims.mapId());
        assertEquals(PLAYER, claims.playerId());
        assertEquals("ATTACKERS", claims.team());
        assertEquals("PlayerOne", claims.playerName());
    }

    @Test
    void anotherSecretCannotForgeTheSignature() {
        String token = sign(SECRET, PLAYER, "ATTACKERS", LATER);
        assertNull(TicketSigner.verify(TicketSigner.randomSecret(), token));
    }

    @Test
    void aTamperedClaimIsRejected() {
        String token = sign(SECRET, PLAYER, "ATTACKERS", LATER);
        char flipped = token.charAt(3) == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, 3) + flipped + token.substring(4);
        assertNull(TicketSigner.verify(SECRET, tampered));
    }

    @Test
    void anExpiredTicketIsRejected() {
        long past = System.currentTimeMillis() - 1_000L;
        assertNull(TicketSigner.verify(SECRET, sign(SECRET, PLAYER, "DEFENDERS", past)));
    }

    @Test
    void aTicketWithoutASecretIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> TicketSigner.sign("", "match-1", "chalet", PLAYER, "ATTACKERS", LATER, "PlayerOne"));
    }

    @Test
    void theTokenNeverCarriesTheSecret() {
        assertTrue(!sign(SECRET, PLAYER, "ATTACKERS", LATER).contains(SECRET));
    }
}
