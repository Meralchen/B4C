package com.tacticalmc.matchmaking;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Whether a map's game server is accepting connections right now.
 *
 * <p>A boot marker only says the world came up once. A game server can stop
 * later - the machine reboots, the process dies, an operator closes it - and a
 * coordinator that kept advertising the map would deal a match nobody can join.
 * The probe is a plain TCP connect to the port that map is declared on, cached
 * for a moment so a lobby refresh cannot turn into a connect burst.
 */
public final class LiveGameServers {
    private static final long CACHE_MILLIS = 2000L;
    private static final int CONNECT_TIMEOUT_MILLIS = 150;
    private static final Map<String, Probe> CACHE = new HashMap<>();

    private LiveGameServers() {
    }

    /** True when {@code mapId} is declared and its game port accepts a connection. */
    public static boolean isListening(String mapId) {
        return isListening(mapId, GamePorts.load(), 0);
    }

    /**
     * The same probe for a deployment whose ports are known to the caller.
     *
     * <p>A single-map server declares no {@code b4c.gamePorts}, so the map it
     * hosts is not in that property; falling back to the server's own game port
     * is what lets a solo/dev server advertise its one validated map instead of
     * an empty rotation. A non-positive fallback keeps the old strict rule for
     * callers that only have the property.
     */
    public static boolean isListening(String mapId, Map<String, Integer> declared, int fallbackPort) {
        if (mapId == null || mapId.isBlank()) {
            return false;
        }
        String id = mapId.trim().toLowerCase(Locale.ROOT);
        Integer configured = declared == null ? null : declared.get(id);
        int port = configured != null && configured > 0 ? configured : fallbackPort;
        if (port <= 0) {
            return false;
        }
        String cacheKey = id + "@" + port;
        long now = System.currentTimeMillis();
        synchronized (CACHE) {
            Probe cached = CACHE.get(cacheKey);
            if (cached != null && now - cached.at() < CACHE_MILLIS) {
                return cached.up();
            }
            boolean up = accepts(port);
            CACHE.put(cacheKey, new Probe(now, up));
            return up;
        }
    }

    private static boolean accepts(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), CONNECT_TIMEOUT_MILLIS);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private record Probe(long at, boolean up) {
    }
}
