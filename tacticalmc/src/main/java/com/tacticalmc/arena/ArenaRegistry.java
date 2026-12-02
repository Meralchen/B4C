package com.tacticalmc.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The map rotation the matchmaking coordinator advertises
 * (the five maps in {@link MapCatalog}) and the bridge from those ids to an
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

    private static final List<String> ROTATION = MapCatalog.ids();
    private static final Map<String, String> DISPLAY_NAMES = MapCatalog.ENTRIES.stream()
            .collect(java.util.stream.Collectors.toUnmodifiableMap(MapCatalog.Entry::id, MapCatalog.Entry::name));

    private ArenaRegistry() {
    }

    /**
     * Rotation in the order the coordinator hands it out: the three built-in maps
     * first, then every arena definition on disk, so a map synced from GitHub is
     * dealt out without a rebuild.
     */
    public static List<String> rotation() {
        List<String> ids = new ArrayList<>(ROTATION);
        for (String id : ArenaIO.listIds()) {
            if (!ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** True when {@code mapId} names a built-in map or an arena on disk. */
    public static boolean isKnown(String mapId) {
        String key = key(mapId);
        return DISPLAY_NAMES.containsKey(key) || ArenaIO.isId(key) && ArenaIO.listIds().contains(key);
    }

    /** Lowercase known id, or the default map for anything unknown. */
    public static String normalize(String mapId) {
        String key = key(mapId);
        if (DISPLAY_NAMES.containsKey(key)) {
            return key;
        }
        return ArenaIO.isId(key) && ArenaIO.listIds().contains(key) ? key : DEFAULT_MAP_ID;
    }

    /** Uppercase display name: the built-in names, or the id in capitals. */
    public static String displayName(String mapId) {
        String id = normalize(mapId);
        return DISPLAY_NAMES.getOrDefault(id, id.toUpperCase(Locale.ROOT));
    }

    /** Authored arena for {@code mapId}, if one has been written. */
    public static Optional<Arena> resolve(String mapId) {
        return ArenaIO.load(normalize(mapId));
    }

    private static String key(String mapId) {
        return mapId == null ? "" : mapId.trim().toLowerCase(Locale.ROOT);
    }
}
