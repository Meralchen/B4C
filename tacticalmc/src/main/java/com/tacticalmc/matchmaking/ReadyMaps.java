package com.tacticalmc.matchmaking;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The maps this deployment has actually boot-validated.
 *
 * <p>Every game server writes a marker for its own map after the boot check
 * accepts that world. The coordinator advertises only markers it can see, so a
 * map cannot be offered from a stale gamePorts entry or a leftover config: if
 * its world did not boot, it is not selectable. The start script shares one
 * {@code config/tacticalmc/ready} directory between the servers.
 */
public final class ReadyMaps {
    private static final String DIRECTORY = "tacticalmc/ready";

    private ReadyMaps() {
    }

    /** Records that this deployment boot-validated the map. */
    public static synchronized void mark(String mapId) {
        if (mapId == null || mapId.isBlank()) {
            return;
        }
        try {
            Path dir = directory();
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(safeName(mapId)), mapId + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            // A marker is an advertisement hint; the boot itself already succeeded.
        }
    }

    /** Removes the marker for a map whose boot check failed. */
    public static synchronized void clear(String mapId) {
        if (mapId == null || mapId.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(directory().resolve(safeName(mapId)));
        } catch (IOException e) {
            // The failed check is already logged; the stale marker is best-effort.
        }
    }

    public static boolean isReady(String mapId) {
        return mapId != null && !mapId.isBlank()
                && Files.isRegularFile(directory().resolve(safeName(mapId)));
    }

    /** The served maps that are ready, in the order the caller listed them. */
    public static List<String> filter(Collection<String> candidates) {
        List<String> ready = new ArrayList<>();
        if (candidates == null) {
            return ready;
        }
        for (String id : candidates) {
            if (isReady(id)) {
                ready.add(id);
            }
        }
        return ready;
    }

    private static Path directory() {
        return FabricLoader.getInstance().getConfigDir().resolve(DIRECTORY);
    }

    /** A map id becomes a plain file name; nothing else is written from it. */
    private static String safeName(String mapId) {
        return mapId.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
