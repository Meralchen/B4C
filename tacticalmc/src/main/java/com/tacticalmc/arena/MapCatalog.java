package com.tacticalmc.arena;

import java.util.List;

/**
 * The maps shipped with B4C TaxtixleMC. The lobby carousel and the matchmaking
 * rotation both read this list so the names a player scrolls through are the
 * worlds that are actually installed in the server pack.
 */
public final class MapCatalog {
    public record Entry(String id, String name) {
    }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("chalet", "CHALET"),
            new Entry("frutiger-aero-mall-1-1", "FRUTIGER AERO MALL"),
            new Entry("frutiger-aero-spawn", "FRUTIGER AERO SPAWN"),
            new Entry("gta-5-galaxy-super-yacht", "GTA 5 GALAXY SUPER YACHT"),
            new Entry("rus", "POST-SOVIET WINTER NEIGHBORHOOD"));

    private MapCatalog() {
    }

    public static List<String> ids() {
        return ENTRIES.stream().map(Entry::id).toList();
    }

    public static String displayName(String id) {
        if (id != null) {
            for (Entry entry : ENTRIES) {
                if (entry.id().equalsIgnoreCase(id.trim())) {
                    return entry.name();
                }
            }
        }
        return id == null ? "" : id.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
