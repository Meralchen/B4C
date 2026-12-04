package com.tacticalmc.arena;

import java.util.List;

/**
 * The maps shipped with B4C TaxtixleMC. The matchmaking rotation and the boot
 * check read this list, and every entry here is a world the server pack ships
 * and the boot check validates. rus is deliberately absent: the archive has no
 * terrain, so it can never be a playable map and must never be advertised.
 */
public final class MapCatalog {
    public record Entry(String id, String name) {
    }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("chalet", "CHALET"),
            new Entry("house", "HOUSE"),
            new Entry("frutiger-aero-mall-1-1", "FRUTIGER AERO MALL"),
            new Entry("frutiger-aero-spawn", "FRUTIGER AERO SPAWN"),
            new Entry("gta-5-galaxy-super-yacht", "GTA 5 GALAXY SUPER YACHT"));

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
