package com.tacticalmc.matchmaking;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

/**
 * Self-contained match tickets shared between the coordinator and the per-map
 * game servers.
 *
 * <p>The coordinator normally keeps tickets in its own process, which a subserver
 * started with {@code -Db4c.matchmaking=false} cannot reach. A ticket is instead
 * signed with an HMAC over the match, map, player, team and expiry; every server
 * that has the same {@code matchmakingSecret} can verify and accept it, so a
 * handed-off ticket no longer "expires" on the port that has to play it.
 */
public final class TicketSigner {
    private static final String SEPARATOR = "|";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The claims a verified ticket proves. */
    public record Claims(String matchId, String mapId, UUID playerId, String team, long expiresAt,
                         String playerName) {
    }

    private TicketSigner() {
    }

    /** A fresh secret for a deployment that did not configure one. */
    public static String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Signs one player's ticket. The token is opaque to the client and never
     * contains the secret.
     */
    public static String sign(String secret, String matchId, String mapId, UUID playerId,
                              String team, long expiresAt, String playerName) {
        if (secret == null || secret.isBlank() || playerId == null) {
            throw new IllegalArgumentException("a ticket needs a secret and a player");
        }
        String payload = clean(matchId) + SEPARATOR + clean(mapId) + SEPARATOR + playerId
                + SEPARATOR + clean(team) + SEPARATOR + expiresAt + SEPARATOR + clean(playerName);
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + mac(secret, encoded);
    }

    /** The claims of a valid, unexpired ticket, or null when it cannot be trusted. */
    public static Claims verify(String secret, String token) {
        if (secret == null || secret.isBlank() || token == null || token.isBlank()) {
            return null;
        }
        int dot = token.lastIndexOf('.');
        if (dot <= 0 || dot == token.length() - 1) {
            return null;
        }
        String encoded = token.substring(0, dot);
        String signature = token.substring(dot + 1);
        String expected = mac(secret, encoded);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(encoded),
                    StandardCharsets.UTF_8).split("\\" + SEPARATOR, -1);
            if (parts.length != 6) {
                return null;
            }
            long expiresAt = Long.parseLong(parts[4]);
            if (expiresAt < System.currentTimeMillis()) {
                return null;
            }
            return new Claims(parts[0], parts[1], UUID.fromString(parts[2]), parts[3], expiresAt,
                    parts[5]);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String mac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HmacSHA256 is unavailable", e);
        }
    }

    /** The separator is reserved, so a crafted name cannot add a claim. */
    private static String clean(String value) {
        return value == null ? "" : value.replace(SEPARATOR, "");
    }
}
