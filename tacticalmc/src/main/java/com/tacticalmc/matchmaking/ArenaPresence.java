package com.tacticalmc.matchmaking;

import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.config.ModConfigs.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Tells the matchmaking coordinator which server is playing a match.
 *
 * <p>One Minecraft server hosts one match at a time. Without this report the
 * coordinator kept forming matches for a map whose server was already in a
 * match, and the arriving player connected to a world that could not seat them:
 * no HUD, no objective, no way back. A report is best effort and always leaves
 * the server thread, so a missing coordinator can never stall the tick.
 */
public final class ArenaPresence {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-arena-presence");

    private ArenaPresence() {
    }

    /** A match started on {@code mapId}; the server is busy until {@link #free}. */
    public static void busy(String mapId, String matchId) {
        report("busy", mapId, matchId);
    }

    /** The match on {@code mapId} is over; the coordinator may deal it again. */
    public static void free(String mapId) {
        report("free", mapId, null);
    }

    private static void report(String action, String mapId, String matchId) {
        if (mapId == null || mapId.isBlank()) {
            return;
        }
        Config config = ModConfigs.get();
        int port = config == null ? 0 : config.matchmakingPort;
        if (port <= 0) {
            return;
        }
        StringBuilder query = new StringBuilder("map=")
                .append(URLEncoder.encode(mapId, StandardCharsets.UTF_8));
        if (matchId != null) {
            query.append("&match=").append(URLEncoder.encode(matchId, StandardCharsets.UTF_8));
        }
        String target = "http://127.0.0.1:" + port + "/arena/" + action + "?" + query;
        Thread thread = new Thread(() -> {
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(2000);
                connection.setReadTimeout(2000);
                connection.setDoOutput(false);
                int status = connection.getResponseCode();
                if (status >= 400) {
                    LOGGER.warn("Coordinator answered {} for {}", status, target);
                }
                connection.disconnect();
            } catch (Exception e) {
                LOGGER.warn("Could not report the arena state to {}: {}", target, e.toString());
            }
        }, "tacticalmc-arena-presence");
        thread.setDaemon(true);
        thread.start();
    }
}
