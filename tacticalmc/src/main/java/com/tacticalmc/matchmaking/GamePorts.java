package com.tacticalmc.matchmaking;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The game servers behind a multi-map deployment, read from
 * {@code -Db4c.gamePorts=chalet=25565,yacht=25570,...}. One Minecraft server can
 * only host the level it loaded, so a coordinator that offers several maps
 * needs one game server per map; this property is how its ports are declared.
 *
 * <p>Without the property the server is a single-map deployment: the
 * coordinator offers the loaded, validated arena only, and
 * {@code -Db4c.matchmaking=false} keeps a subserver from starting a second
 * coordinator on the same port.
 */
public final class GamePorts {
    public static final String PROPERTY = "b4c.gamePorts";
    public static final String MATCHMAKING_PROPERTY = "b4c.matchmaking";

    private GamePorts() {
    }

    /** Parsed map id to port, in declaration order; empty for a single server. */
    public static Map<String, Integer> load() {
        Map<String, Integer> ports = new LinkedHashMap<>();
        String raw = System.getProperty(PROPERTY, "").trim();
        if (raw.isEmpty()) {
            return ports;
        }
        for (String entry : raw.split(",")) {
            String[] parts = entry.trim().split("=");
            if (parts.length != 2) {
                continue;
            }
            String id = parts[0].trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) {
                continue;
            }
            try {
                int port = Integer.parseInt(parts[1].trim());
                if (port >= 1 && port <= 65535) {
                    ports.put(id, port);
                }
            } catch (NumberFormatException ignored) {
                // A malformed entry is skipped; the rest of the deployment still works.
            }
        }
        return ports;
    }

    /** True when {@code mapId} is hosted on a different port than {@code localPort}. */
    public static boolean hostedElsewhere(String mapId, int localPort) {
        Integer port = load().get(mapId == null ? "" : mapId.trim().toLowerCase(Locale.ROOT));
        return port != null && port != localPort;
    }

    /** False on a subserver that must not bind the coordinator port. */
    public static boolean matchmakingEnabled() {
        return !"false".equalsIgnoreCase(System.getProperty(MATCHMAKING_PROPERTY, "true").trim());
    }
}
