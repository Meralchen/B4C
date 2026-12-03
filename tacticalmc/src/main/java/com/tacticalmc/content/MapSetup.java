package com.tacticalmc.content;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaIO;
import com.tacticalmc.arena.ArenaPoint;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The operator-facing map authoring folder and classifier.
 *
 * <p>Maps live under {@code config/tacticalmc/content/maps/}, the same folder
 * the GitHub map sync writes into, so one archive serves both the sync and the
 * operator's inbox and a pack never ships the same map twice. A map may be a
 * world folder or a ZIP of one; {@link #classify(String, String)} copies it to
 * a server world folder and creates a draft arena. The draft has no playable
 * points until the operator runs the {@code /b4c arena} commands and
 * {@code /b4c arena check}.
 */
public final class MapSetup {
    /** The folder inside {@code config/} that holds archives and the inbox. */
    public static final String CONFIG_FOLDER = "tacticalmc/content/maps";
    /** Root the mod creates in the game directory; {@link MapSync} uses the same folder. */
    public static final String MAPS_FOLDER = "config/" + CONFIG_FOLDER;

    private MapSetup() {
    }

    public static Path mapsDirectory() {
        return FabricLoader.getInstance().getGameDir().resolve(MAPS_FOLDER);
    }

    /** Creates the map folder and a short operator note beside the maps. */
    public static Path ensureMapsDirectory() {
        Path directory = mapsDirectory();
        try {
            Files.createDirectories(directory);
            Path readme = directory.resolve("README.txt");
            if (Files.notExists(readme)) {
                Files.writeString(readme, """
                        B4C TaxtixleMC map inbox
                        ========================
                        The GitHub sync and the bundled server pack write their
                        archives here too. Put a map ZIP or an unpacked world
                        folder here, then run:

                          /b4c arena classify <file-or-folder> <arena-name>

                        The classified world is copied to the server root and a draft
                        arena is created in config/tacticalmc/arenas/. Point
                        level-name at that world, restart, and use:

                          /b4c arena teleport <arena-name>
                          /b4c arena setspawn hostage
                          /b4c arena setspawn attackers
                          /b4c arena setspawn defenders
                          /b4c arena setspawn extraction
                          /b4c arena intro pos 1
                          /b4c arena intro pos 2
                          /b4c arena setworldborder
                          /b4c arena check <arena-name>

                        A map is not dealt from the lobby until check passes.
                        """);
            }
            return directory;
        } catch (IOException e) {
            return directory;
        }
    }

    /** One classification result, including the folder the operator must load. */
    public record Result(boolean ok, String id, String worldDirectory, String message) {
    }

    /**
     * Finds {@code sourceArg} in the map inbox (or as an absolute/game-relative
     * path), copies the world into the server root as {@code name}, reads its
     * spawn and creates or updates a draft arena.
     */
    public static Result classify(String sourceArg, String name) {
        if (sourceArg == null || sourceArg.isBlank()) {
            return new Result(false, "", null, "Give a map ZIP, world folder or file name.");
        }
        if (name == null || name.isBlank()) {
            return new Result(false, "", null, "Give the arena a name, for example chalet.");
        }
        String id = MapInstaller.idFor(name);
        if (!ArenaIO.isId(id)) {
            return new Result(false, id, null, "Arena names need letters, digits, '-' or '_'.");
        }
        Path gameDir = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        Path mapsDir = mapsDirectory().toAbsolutePath().normalize();
        ensureMapsDirectory();

        Path source = resolveSource(gameDir, mapsDir, sourceArg);
        if (source == null) {
            return new Result(false, id, null, "No map called '" + sourceArg
                    + "' in " + mapsDir + ". Put the ZIP or world folder there and try again.");
        }
        String lower = source.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".rar")) {
            return new Result(false, id, null, "That is a RAR; Java cannot unpack it. Re-zip it as .zip.");
        }

        Path target = gameDir.resolve(id).normalize();
        if (!target.startsWith(gameDir)) {
            return new Result(false, id, null, "Refusing to write outside the server directory.");
        }
        try {
            if (Files.isDirectory(source) && source.equals(target)) {
                // Already a server world: classify in place.
            } else if (Files.isRegularFile(target.resolve("level.dat"))) {
                // A previously installed world is reused; only the arena metadata changes.
            } else if (Files.isDirectory(source)) {
                Path worldRoot = worldRoot(source);
                if (worldRoot == null) {
                    return new Result(false, id, null, "That folder does not contain a level.dat world.");
                }
                Files.createDirectories(target);
                copyTree(worldRoot, target);
            } else {
                Files.createDirectories(target);
                int written = MapInstaller.unpack(source, target);
                if (written == 0) {
                    return new Result(false, id, null, "The archive contains no world files.");
                }
            }

            Optional<NbtReader.LevelData> level = NbtReader.read(target.resolve("level.dat"));
            if (level.isEmpty()) {
                return new Result(false, id, target.toString(),
                        "Copied the world but could not read level.dat at " + target);
            }
            NbtReader.LevelData data = level.get();
            boolean existing = ArenaIO.loadEditable(id).isPresent();
            Arena arena = ArenaIO.loadEditable(id).orElseGet(() -> new Arena(id,
                    name.replace('-', ' ').replace('_', ' ').toUpperCase(Locale.ROOT),
                    Arena.MODE_HOSTAGE_RESCUE));
            arena.source(source.getFileName().toString()).world(id);
            if (!existing) {
                arena.center(new ArenaPoint(data.spawnX(), data.spawnY() + 1, data.spawnZ()))
                        .borderRadius(0.0D).checked(false);
            }
            if (!ArenaIO.save(arena)) {
                return new Result(false, id, target.toString(),
                        "World copied to " + target + " but the draft arena could not be saved.");
            }
            String nameShown = data.name().isBlank() ? id : data.name();
            return new Result(true, id, target.toString(),
                    "Classified '" + nameShown + "' as arena '" + id + "' at " + target
                            + ". Set level-name=" + id + " in server.properties, restart, then: "
                            + "/b4c arena teleport " + id + " and set its points. "
                            + "Run /b4c arena check " + id + "; only checked maps are dealt.");
        } catch (IOException | RuntimeException e) {
            return new Result(false, id, target.toString(), "Could not classify the map: " + e.getMessage());
        }
    }

    private static Path resolveSource(Path gameDir, Path mapsDir, String sourceArg) {
        Path direct = gameDir.resolve(sourceArg).normalize();
        if (Files.exists(direct)) {
            return direct;
        }
        Path inMaps = mapsDir.resolve(sourceArg).normalize();
        if (Files.exists(inMaps)) {
            return inMaps;
        }
        String wanted = MapInstaller.matchKey(sourceArg);
        if (!Files.isDirectory(mapsDir)) {
            return null;
        }
        try (Stream<Path> entries = Files.list(mapsDir)) {
            return entries.filter(path -> {
                String file = path.getFileName().toString();
                String lower = file.toLowerCase(Locale.ROOT);
                int dot = lower.lastIndexOf('.');
                String base = dot > 0 ? lower.substring(0, dot) : lower;
                return MapInstaller.matchKey(file).equals(wanted) || MapInstaller.matchKey(base).equals(wanted);
            }).findFirst().orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    /** A folder itself, or its single top-level world folder, if it has level.dat. */
    private static Path worldRoot(Path folder) throws IOException {
        if (Files.isRegularFile(folder.resolve("level.dat"))) {
            return folder;
        }
        try (Stream<Path> entries = Files.list(folder)) {
            return entries.filter(Files::isDirectory)
                    .filter(path -> Files.isRegularFile(path.resolve("level.dat")))
                    .findFirst().orElse(null);
        }
    }

    private static void copyTree(Path source, Path target) throws IOException {
        Path root = source.toAbsolutePath().normalize();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path path : files.toList()) {
                Path destination = target.resolve(root.relativize(path).toString()).normalize();
                if (!destination.startsWith(target)) {
                    continue;
                }
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else if (Files.isRegularFile(path)) {
                    Path parent = destination.getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }
                    Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
