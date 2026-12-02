package com.tacticalmc.content;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaIO;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.match.Team;
import com.tacticalmc.TacticalMod;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Turns a downloaded map archive into a playable map: unpacks the world into the
 * server's run directory and writes an arena for it anchored at the world's own
 * spawn, so {@code level-name=<id>} plus {@code /fps start <id>} runs a match on
 * the map's real terrain instead of a procedural box.
 *
 * <p>The arena is a first pass, not a surveyed layout: attacker and defender
 * spawns sit in six-block rings on opposite sides of the spawn point, the hostage
 * in the far ring and the extraction beside the near one. An operator who wants a
 * considered layout edits the generated JSON, which is the same format an
 * authored arena uses.
 */
public final class MapInstaller {
    /** Half-distance between the two spawn rings, in blocks. */
    private static final int SPAWN_RING = 6;
    private static final int SIDE_OFFSET = 18;

    /**
     * @param ok             whether the map was installed
     * @param id             map id, the arena id and the world folder name
     * @param worldDirectory the world folder written, or null
     * @param arenaFile      the generated arena, or null
     * @param message        one line for the command output or the log
     */
    public record Result(boolean ok, String id, String worldDirectory, String arenaFile, String message) {
    }

    private MapInstaller() {
    }

    /** Archives available to install, from the content sync. */
    public static List<String> archives(Path configDir) {
        return MapSync.localArchives(configDir);
    }

    /** Finds {@code name} in the synced archives, case-insensitively, with or without extension. */
    public static Optional<Path> resolve(Path configDir, String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String wanted = matchKey(name);
        Path folder = configDir.resolve(MapSync.ARCHIVES_FOLDER);
        for (String archive : archives(configDir)) {
            String lower = archive.toLowerCase(Locale.ROOT);
            int dot = lower.lastIndexOf('.');
            String base = dot > 0 ? lower.substring(0, dot) : lower;
            if (matchKey(lower).equals(wanted) || matchKey(base).equals(wanted)) {
                return Optional.of(folder.resolve(archive));
            }
        }
        // Anything else that was synced - a .rar the sync kept but cannot unpack -
        // still resolves, so the command can say why it will not be installed. The
        // folder is listed rather than guessed at, because archive names have
        // capitals (`Chalet.rar`) and a guessed lower-case path misses on Linux.
        try (java.util.stream.Stream<Path> files = Files.list(folder)) {
            for (Path candidate : files.toList()) {
                String lower = candidate.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".rar") && !lower.endsWith(".zip")) {
                    continue;
                }
                String base = lower.substring(0, lower.lastIndexOf('.'));
                if (matchKey(lower).equals(wanted) || matchKey(base).equals(wanted)) {
                    return Optional.of(candidate);
                }
            }
        } catch (IOException ignored) {
            // missing or unreadable folder: the caller reports no such map
        }
        return Optional.empty();
    }

    /**
     * Comparison key for archive names: case, spaces, underscores and runs of
     * punctuation all fold to one hyphen, so {@code frutiger aero spawn} finds
     * {@code frutiger-aero-spawn.zip}.
     */
    static String matchKey(String name) {
        String key = name == null ? "" : name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return key;
    }

    /** Lower-case, file-safe map id derived from an archive name. */
    public static String idFor(String archiveName) {
        String name = archiveName == null ? "" : archiveName;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String id = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "-")
                .replaceAll("^-+|-+$", "");
        return id.isEmpty() ? "map" : id.length() > 32 ? id.substring(0, 32) : id;
    }

    /** A spawn point supplied by the operator, for worlds that record none. */
    public record Spawn(int x, int y, int z) {
    }

    /** Installs with the spawn recorded in the world, or the origin when it has none. */
    public static Result install(Path configDir, Path runDirectory, String archiveName) {
        return install(configDir, runDirectory, archiveName, null);
    }

    /**
     * Installs {@code archiveName}: unpacks the world, reads its spawn (or uses
     * {@code fallback}) and writes the arena. Never throws; every failure is a
     * result with a message.
     */
    public static Result install(Path configDir, Path runDirectory, String archiveName, Spawn fallback) {
        if (configDir == null || runDirectory == null) {
            return new Result(false, "", null, null, "no config or run directory");
        }
        Path archive = resolve(configDir, archiveName).orElse(null);
        if (archive == null) {
            return new Result(false, "", null, null, "No synced map called '" + archiveName
                    + "'. Run /fps maps sync, then /fps maps to see them.");
        }
        String fileName = archive.getFileName().toString();
        if (fileName.toLowerCase(Locale.ROOT).endsWith(".rar")) {
            return new Result(false, "", null, null, fileName
                    + " is a RAR archive and Java cannot open it; re-zip it as .zip and sync again.");
        }
        String id = idFor(fileName);
        // The game directory can be relative (".") when the server is launched from
        // its own folder, so anchor both sides before the containment check.
        Path root = runDirectory.toAbsolutePath().normalize();
        Path world = root.resolve(id).normalize();
        if (!world.startsWith(root)) {
            return new Result(false, id, null, null, "Refusing to write outside the server directory");
        }
        try {
            if (Files.isRegularFile(world.resolve("level.dat"))) {
                return new Result(false, id, world.toString(), null, "World '" + id
                        + "' is already installed at " + world + "; delete it to reinstall.");
            }
            Files.createDirectories(world);
            int written = unpack(archive, world);
            if (written == 0) {
                return new Result(false, id, world.toString(), null, fileName
                        + " has no world files; nothing was installed.");
            }
            Optional<NbtReader.LevelData> level = NbtReader.read(world.resolve("level.dat"));
            if (level.isEmpty()) {
                return new Result(false, id, world.toString(), null, "Installed the world at " + world
                        + " but could not read level.dat; write an arena by hand.");
            }
            NbtReader.LevelData data = level.get();
            boolean usedFallback = fallback != null || !data.hasSpawn();
            int spawnX = fallback != null ? fallback.x() : data.spawnX();
            int spawnY = fallback != null ? fallback.y() : data.spawnY();
            int spawnZ = fallback != null ? fallback.z() : data.spawnZ();
            Arena arena = arenaFor(id, spawnX, spawnY, spawnZ);
            boolean saved = ArenaIO.save(arena);
            Path arenaFile = ArenaIO.directory().resolve(id + ".json");
            if (!saved) {
                return new Result(false, id, world.toString(), null, "World installed at " + world
                        + " but the arena could not be written to " + arenaFile);
            }
            String where = fallback != null
                    ? "at the coordinates you gave (" + spawnX + ", " + spawnY + ", " + spawnZ + ")"
                    : data.hasSpawn()
                            ? "at the world spawn (" + spawnX + ", " + spawnY + ", " + spawnZ + ")"
                            : "at the origin (0, 64, 0) because level.dat records no spawn; "
                                    + "re-install with /fps map install <x> <y> <z> <archive> or edit the arena";
            Path arenaShown = arenaFile.toAbsolutePath().normalize();
            return new Result(true, id, world.toString(), arenaShown.toString(),
                    "Map '" + data.name() + "' installed at " + world + " with arena " + arenaShown
                            + " anchored " + where + ". Set level-name=" + id
                            + " in server.properties and restart, then /b4c start " + id + ".");
        } catch (IOException | RuntimeException e) {
            TacticalMod.LOGGER.warn("Could not install the map {}", fileName, e);
            return new Result(false, id, world.toString(), null, "Could not install " + fileName + ": "
                    + e.getMessage());
        }
    }

    /**
     * Arena anchored on the spawn: alpha (attackers) to the west, bravo
     * (defenders) to the east with the hostage, extraction behind alpha.
     */
    public static Arena arenaFor(String id, int spawnX, int spawnY, int spawnZ) {
        Arena arena = new Arena(id, displayName(id), Arena.MODE_HOSTAGE_RESCUE);
        int y = spawnY + 1;
        ArenaPoint center = new ArenaPoint(spawnX, y, spawnZ);
        ArenaPoint extraction = new ArenaPoint(spawnX - SIDE_OFFSET, y, spawnZ);
        ArenaPoint hostage = new ArenaPoint(spawnX + SIDE_OFFSET, y, spawnZ);
        arena.center(center);
        arena.hostage(hostage);
        arena.extraction(extraction);
        arena.podium(new ArenaPoint(spawnX, y, spawnZ + SIDE_OFFSET));
        arena.source("generated").world(id).borderRadius(96.0D).checked(true);
        arena.setIntro(0, new Arena.IntroPoint(spawnX - 20.5D, y + 14.0D, spawnZ - 20.5D,
                45.0F, 25.0F));
        arena.setIntro(1, new Arena.IntroPoint(spawnX + 20.5D, y + 14.0D, spawnZ + 20.5D,
                225.0F, 25.0F));
        ring(arena, Team.ALPHA, extraction, y);
        ring(arena, Team.BRAVO, hostage, y);
        return arena;
    }

    private static void ring(Arena arena, Team team, ArenaPoint around, int y) {
        for (int index = 0; index < 6; index++) {
            double angle = Math.PI * 2.0 * index / 6.0;
            arena.addSpawn(team, new ArenaPoint(
                    around.x() + (int) Math.round(Math.cos(angle) * SPAWN_RING),
                    y,
                    around.z() + (int) Math.round(Math.sin(angle) * SPAWN_RING)));
        }
    }

    private static String displayName(String id) {
        return id.replace('-', ' ').replace('_', ' ').toUpperCase(Locale.ROOT);
    }

    /**
     * Extracts a world archive into {@code target}. A save usually has one top
     * folder ({@code "Frutiger Aero Spawn/level.dat"}); that folder is stripped so
     * the world lands directly in {@code target}. Entries that would escape the
     * target are skipped, and the count of files written is returned.
     */
    public static int unpack(Path archive, Path target) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            String prefix = commonPrefix(zip);
            int written = 0;
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName().replace('\\', '/');
                if (!prefix.isEmpty()) {
                    if (!name.startsWith(prefix)) {
                        continue;
                    }
                    name = name.substring(prefix.length());
                }
                if (name.isBlank()) {
                    continue;
                }
                Path destination = target.resolve(name).normalize();
                if (!destination.startsWith(target.normalize())) {
                    continue;
                }
                Path parent = destination.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
                }
                written++;
            }
            return written;
        }
    }

    /**
     * The folder name every {@code level.dat} sits under, with its trailing slash,
     * or an empty string for an archive of loose files.
     */
    static String commonPrefix(ZipFile zip) {
        List<String> roots = new ArrayList<>();
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName().replace('\\', '/');
            if (!name.endsWith("level.dat")) {
                continue;
            }
            int slash = name.lastIndexOf('/');
            String root = slash < 0 ? "" : name.substring(0, slash + 1);
            if (!roots.contains(root)) {
                roots.add(root);
            }
        }
        return roots.size() == 1 ? roots.get(0) : "";
    }
}
