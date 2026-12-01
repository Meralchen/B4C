package com.tacticalmc.arena;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The map rotation the matchmaking coordinator advertises
 * ({@code chalet → house → yacht}) and the bridge from those ids to an
 * {@link Arena}.
 *
 * <p>An id is resolved to an authored arena when
 * {@code config/tacticalmc/arenas/<id>.json} exists; otherwise the procedural
 * builder supplies the map. Unknown ids always fall back to the first map, so a
 * typo in a packet cannot break a match.
 */
public final class ArenaRegistry {
    /** Map used when nothing better is known. */
    public static final String DEFAULT_MAP_ID = "chalet";

    private static final List<String> ROTATION = List.of("chalet", "house", "yacht");
    private static final Map<String, String> DISPLAY_NAMES = Map.of(
            "chalet", "CHALET",
            "house", "HOUSE",
            "yacht", "YACHT");

    private ArenaRegistry() {
    }

    /** Rotation in the order the coordinator hands it out. */
    public static List<String> rotation() {
        return ROTATION;
    }

    /** True when {@code mapId} names a map in the rotation. */
    public static boolean isKnown(String mapId) {
        return DISPLAY_NAMES.containsKey(key(mapId));
    }

    /** Lowercase rotation id, or the default map for anything unknown. */
    public static String normalize(String mapId) {
        String key = key(mapId);
        return DISPLAY_NAMES.containsKey(key) ? key : DEFAULT_MAP_ID;
    }

    /** Uppercase name for the HUD and the loading screen. */
    public static String displayName(String mapId) {
        return DISPLAY_NAMES.get(normalize(mapId));
    }

    /** Authored arena for {@code mapId}, if one has been written. */
    public static Optional<Arena> resolve(String mapId) {
        return ArenaIO.load(normalize(mapId));
    }

    private static String key(String mapId) {
        return mapId == null ? "" : mapId.trim().toLowerCase(Locale.ROOT);
    }
}
