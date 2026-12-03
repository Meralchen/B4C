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
        if (mapId == null || mapId.isBlank()) {
            return false;
        }
        String id = mapId.trim().toLowerCase(Locale.ROOT);
        Integer port = GamePorts.load().get(id);
        if (port == null || port <= 0) {
            return false;
        }
        long now = System.currentTimeMillis();
        synchronized (CACHE) {
            Probe cached = CACHE.get(id);
            if (cached != null && now - cached.at() < CACHE_MILLIS) {
                return cached.up();
            }
            boolean up = accepts(port);
            CACHE.put(id, new Probe(now, up));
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
