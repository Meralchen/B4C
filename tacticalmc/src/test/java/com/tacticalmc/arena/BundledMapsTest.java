package com.tacticalmc.arena;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The repo's map artifacts and their authored arenas are the provisioning input. */
class BundledMapsTest {
    @Test
    void everyCatalogMapHasAnArchiveAndAnArenaThatLoads() {
        Path maps = Path.of("..", "maps").toAbsolutePath().normalize();
        assertTrue(Files.isDirectory(maps), "bundled maps directory is missing: " + maps);

        Set<String> archives = idsOf(maps, ".zip");
        Map<String, String> archiveIds = Map.of(
                "chalet", "Chalet",
                "house", "House",
                "frutiger-aero-mall-1-1", "FRUTIGER AERO MALL 1.1",
                "frutiger-aero-spawn", "frutiger-aero-spawn",
                "gta-5-galaxy-super-yacht", "gta-5-galaxy-super-yacht");
        for (String id : MapCatalog.ids()) {
            Path arenaFile = maps.resolve("arenas").resolve(id + ".json");
            assertTrue(Files.isRegularFile(arenaFile), "missing arena " + arenaFile);

            Arena arena = ArenaIO.load(arenaFile)
                    .orElseThrow(() -> new AssertionError("arena did not load: " + arenaFile));
            assertEquals(id, arena.id());
            assertTrue(archives.contains(archiveIds.get(id)),
                    "no world archive for " + id + " in " + archives);
        }
    }

    private static Set<String> idsOf(Path dir, String suffix) {
        try (var files = Files.list(dir)) {
            List<String> names = files.map(path -> path.getFileName().toString())
                    .filter(name -> name.toLowerCase(java.util.Locale.ROOT).endsWith(suffix))
                    .map(name -> name.substring(0, name.length() - suffix.length()))
                    .collect(Collectors.toList());
            return Set.copyOf(names);
        } catch (java.io.IOException e) {
            throw new AssertionError("could not list " + dir, e);
        }
    }
}
