package com.tacticalmc.arena;

import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

/**
 * Pre-setup of the shipped maps: on server start every id in {@link MapCatalog}
 * is loaded from {@code config/tacticalmc/arenas/}, its points are checked, and
 * an arena that is complete but was never marked checked is marked ready so
 * {@code /b4c start} accepts it. A missing or incomplete map is reported and
 * skipped; the server never fails to boot because of it.
 */
public final class ArenaBootCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-arena");

    private ArenaBootCheck() {
    }

    /** Runs the check and logs one line per map plus a summary. */
    public static void run(MinecraftServer server) {
        List<String> ids = MapCatalog.ids();
        String level = server == null ? "" : server.getSaveProperties().getLevelName();
        int ready = 0;
        int inLevel = 0;
        LOGGER.info("Pre-setting up {} B4C map(s) for level '{}'", ids.size(), level);
        for (String id : ids) {
            Optional<Arena> loaded = ArenaIO.loadEditable(id);
            if (loaded.isEmpty()) {
                LOGGER.warn("  {}: MISSING - no arena file at config/tacticalmc/arenas/{}.json", id, id);
                continue;
            }
            Arena arena = loaded.get();
            List<String> issues = arena.setupIssues();
            if (!issues.isEmpty()) {
                LOGGER.warn("  {}: NOT READY - {}", id, String.join("; ", issues));
                continue;
            }
            if (!arena.checked()) {
                arena.checked(true);
                if (!ArenaIO.save(arena)) {
                    LOGGER.warn("  {}: complete but could not be marked ready", id);
                } else {
                    LOGGER.info("  {}: marked ready at boot", id);
                }
            }
            ready++;
            boolean here = arena.world().equalsIgnoreCase(level);
            if (here) {
                inLevel++;
            }
            LOGGER.info("  {}: READY (world '{}'{})", id, arena.world(),
                    here ? "" : ", needs level-name=" + arena.world());
        }
        LOGGER.info("B4C arenas: {}/{} ready, {} playable on this level ('{}')",
                ready, ids.size(), inLevel, level);
    }
}
