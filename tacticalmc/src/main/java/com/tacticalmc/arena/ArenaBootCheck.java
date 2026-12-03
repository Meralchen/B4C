package com.tacticalmc.arena;

import com.tacticalmc.match.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Validates the shipped maps against the loaded world on server start. An arena
 * is marked ready only when its points stand on real floors, sit inside the
 * border and can be walked between; a map in another level is reported as not
 * checked instead of being trusted. A failure is written back as
 * {@code checked: false} so {@code /b4c start} refuses it, and the concrete
 * reasons are logged.
 */
public final class ArenaBootCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-arena");

    private ArenaBootCheck() {
    }

    /** Runs the check and logs one line per map plus a summary. */
    public static void run(MinecraftServer server) {
        List<String> ids = MapCatalog.ids();
        // level.dat's display name is the level identity that matches every
        // arena name ('Frutiger Aero Mall'); the overworld registry key is always
        // 'overworld' and getSavePath(ROOT) resolves to the server directory, so
        // neither can select a map.
        ServerWorld world = server == null ? null : server.getOverworld();
        String level = server == null ? "" : server.getSaveProperties().getLevelName();
        int ready = 0;
        int elsewhere = 0;
        LOGGER.info("Validating {} B4C map(s) against level '{}'", ids.size(), level);
        for (String id : ids) {
            Optional<Arena> loaded = ArenaIO.loadEditable(id);
            if (loaded.isEmpty()) {
                LOGGER.warn("  {}: MISSING - no arena file at config/tacticalmc/arenas/{}.json", id, id);
                continue;
            }
            Arena arena = loaded.get();
            // A map declared with a different game port is hosted by another
            // server; that boot validates it and this one must not clear it.
            if (com.tacticalmc.matchmaking.GamePorts.hostedElsewhere(id, server.getServerPort())) {
                LOGGER.info("  {}: hosted on another game server; that server validates it", id);
                continue;
            }
            boolean here = level.equalsIgnoreCase(arena.name());
            if (!here) {
                elsewhere++;
                // A level that is not loaded cannot be trusted: clear any shipped
                // checked flag so a fresh pack does not advertise an arena whose
                // points were never validated on this boot.
                if (arena.checked()) {
                    arena.checked(false);
                    if (!ArenaIO.save(arena)) {
                        LOGGER.warn("  {}: could not clear the stale checked flag", id);
                    }
                }
                LOGGER.info("  {}: NOT CHECKED - world '{}' is not loaded; "
                                + "start level-name={} to validate its points",
                        id, arena.world(), arena.world());
                continue;
            }
            List<String> issues = new ArrayList<>(arena.setupIssues());
            if (issues.isEmpty()) {
                issues.addAll(ArenaValidator.validate(world, arena));
            }
            if (!issues.isEmpty()) {
                // A marker from an older boot must not keep this map selectable.
                com.tacticalmc.matchmaking.ReadyMaps.clear(id);
                if (arena.checked()) {
                    arena.checked(false);
                    if (!ArenaIO.save(arena)) {
                        LOGGER.warn("  {}: could not save the failed check", id);
                    }
                }
                LOGGER.warn("  {}: NOT READY - {}", id, String.join("; ", issues));
                continue;
            }
            if (!arena.checked()) {
                arena.checked(true);
                if (!ArenaIO.save(arena)) {
                    LOGGER.warn("  {}: validated but could not be marked ready", id);
                }
            }
            com.tacticalmc.matchmaking.ReadyMaps.mark(id);
            ready++;
            int points = arena.spawns(Team.ALPHA).size()
                    + arena.spawns(Team.BRAVO).size() + 2;
            LOGGER.info("  {}: READY - validated {} points, the border and the on-foot routes",
                    id, points);
        }
        LOGGER.info("B4C arenas: {}/{} ready and validated on level '{}'; "
                        + "{} not validated on another level",
                ready, ids.size(), level, elsewhere);
    }
}
