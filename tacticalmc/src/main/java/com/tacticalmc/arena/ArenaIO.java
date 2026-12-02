package com.tacticalmc.arena;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.tacticalmc.match.Team;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Authored arenas: {@code config/tacticalmc/arenas/<id>.json}, in the format
 * from {@code docs/07-ARENAS.md} — points are absolute world coordinates, so
 * the map itself is built in the world and only the markers live in JSON.
 *
 * <p>{@link #load(Path)} and {@link #save(Path, Arena)} are plain filesystem
 * calls so the format can be round-tripped in a test; {@link #load(String)} and
 * {@link #save(Arena)} use the Fabric config directory.
 */
public final class ArenaIO {
    /** Folder under the config directory. */
    public static final String FOLDER = "tacticalmc/arenas";
    private static final String EXTENSION = ".json";

    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-arena");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ArenaIO() {
    }

    public static Path directory() {
        return FabricLoader.getInstance().getConfigDir().resolve(FOLDER);
    }

    /** Arena ids are file-safe, lower case and at most 32 characters. */
    public static boolean isId(String id) {
        return id != null && id.matches("[a-z0-9_-]{1,32}");
    }

    /**
     * Arena ids present on disk, lower case and sorted. These are the authored or
     * GitHub-synced arenas the controller can be asked for by name; an unreadable
     * file is still listed, because it is the operator's job to fix it and
     * {@link #load(String)} says why it is empty.
     */
    public static List<String> listIds() {
        Path directory = directory();
        List<String> ids = new ArrayList<>();
        if (!Files.isDirectory(directory)) {
            return ids;
        }
        try (java.util.stream.Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString().toLowerCase(Locale.ROOT))
                    .filter(name -> name.endsWith(EXTENSION))
                    .map(name -> name.substring(0, name.length() - EXTENSION.length()))
                    .filter(ArenaIO::isId)
                    .sorted()
                    .forEach(ids::add);
        } catch (IOException e) {
            LOGGER.warn("Could not list the arenas in {}", directory, e);
        }
        return ids;
    }

    /** Loads {@code config/tacticalmc/arenas/<id>.json}. */
    public static Optional<Arena> load(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return load(directory().resolve(id.trim().toLowerCase(Locale.ROOT) + EXTENSION));
    }

    /**
     * Reads one arena file for gameplay. Missing, malformed and un-checked files
     * all return {@link Optional#empty()} and log why, so a bad map never starts a
     * match. The authoring commands use {@link #loadEditable(Path)} instead.
     */
    public static Optional<Arena> load(Path file) {
        Optional<Arena> loaded = read(file);
        if (loaded.isPresent() && !loaded.get().isReady()) {
            LOGGER.warn("Arena {} is not checked or still has setup issues: {}", file,
                    String.join("; ", loaded.get().setupIssues()));
            return Optional.empty();
        }
        return loaded;
    }

    /** Reads any arena, including a draft, so the authoring commands can edit it. */
    public static Optional<Arena> loadEditable(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return loadEditable(directory().resolve(id.trim().toLowerCase(Locale.ROOT) + EXTENSION));
    }

    /** Reads one arena file without requiring it to be checked. */
    public static Optional<Arena> loadEditable(Path file) {
        return read(file);
    }

    private static Optional<Arena> read(Path file) {
        if (file == null || Files.notExists(file)) {
            return Optional.empty();
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Data data = GSON.fromJson(reader, Data.class);
            if (data == null) {
                LOGGER.warn("Arena file {} is empty", file);
                return Optional.empty();
            }
            return Optional.of(data.toArena(fallbackId(file)));
        } catch (IOException | JsonParseException | IllegalStateException e) {
            LOGGER.warn("Could not read arena {}", file, e);
            return Optional.empty();
        }
    }

    /** Writes {@code config/tacticalmc/arenas/<id>.json}. */
    public static boolean save(Arena arena) {
        if (arena == null) {
            return false;
        }
        return save(directory().resolve(arena.id() + EXTENSION), arena);
    }

    /** Writes one arena file, creating parent directories. */
    public static boolean save(Path file, Arena arena) {
        if (file == null || arena == null) {
            return false;
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(Data.of(arena), writer);
            }
            return true;
        } catch (IOException e) {
            LOGGER.warn("Could not write arena {}", file, e);
            return false;
        }
    }

    private static String fallbackId(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return (dot > 0 ? name.substring(0, dot) : name).toLowerCase(Locale.ROOT);
    }

    /** JSON shape from {@code docs/07-ARENAS.md}; points are {@code [x, y, z]}. */
    private static final class Data {
        String id;
        String name;
        String mode;
        int[] center;
        int[] hostage;
        int[] extraction;
        int[] podium;
        double extractionRadius = Arena.DEFAULT_EXTRACTION_RADIUS;
        String source;
        String world;
        double borderRadius;
        boolean checked;
        List<IntroData> intro;
        List<int[]> alphaSpawns;
        List<int[]> bravoSpawns;

        Arena toArena(String fallbackId) {
            String resolvedId = isBlank(this.id) ? fallbackId : this.id.trim().toLowerCase(Locale.ROOT);
            Arena arena = new Arena(resolvedId, this.name, this.mode);
            ArenaPoint centerPoint = point(this.center);
            if (centerPoint != null) {
                arena.center(centerPoint);
            }
            arena.hostage(point(this.hostage));
            arena.extraction(point(this.extraction));
            arena.podium(point(this.podium));
            if (this.extractionRadius > 0.0D) {
                arena.extractionRadius(this.extractionRadius);
            }
            arena.source(this.source).world(this.world).borderRadius(this.borderRadius)
                    .checked(this.checked);
            if (this.intro != null) {
                for (int index = 0; index < this.intro.size(); index++) {
                    IntroData pose = this.intro.get(index);
                    if (pose != null) {
                        arena.setIntro(index, new Arena.IntroPoint(pose.x, pose.y, pose.z,
                                pose.yaw, pose.pitch));
                    }
                }
            }
            addSpawns(arena, Team.ALPHA, this.alphaSpawns);
            addSpawns(arena, Team.BRAVO, this.bravoSpawns);
            return arena;
        }

        static Data of(Arena arena) {
            Data data = new Data();
            data.id = arena.id();
            data.name = arena.name();
            data.mode = arena.mode();
            data.center = array(arena.center());
            data.hostage = array(arena.hostage());
            data.extraction = array(arena.extraction());
            data.podium = array(arena.podium());
            data.extractionRadius = arena.extractionRadius();
            data.source = arena.source();
            data.world = arena.world();
            data.borderRadius = arena.borderRadius();
            data.checked = arena.checked();
            data.intro = new ArrayList<>();
            for (Arena.IntroPoint pose : arena.introPoints()) {
                data.intro.add(new IntroData(pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch()));
            }
            data.alphaSpawns = arrays(arena.spawns(Team.ALPHA));
            data.bravoSpawns = arrays(arena.spawns(Team.BRAVO));
            return data;
        }

        private static void addSpawns(Arena arena, Team team, List<int[]> raw) {
            if (raw == null) {
                return;
            }
            for (int[] point : raw) {
                arena.addSpawn(team, point(point));
            }
        }

        private static ArenaPoint point(int[] raw) {
            return raw == null || raw.length < 3 ? null : new ArenaPoint(raw[0], raw[1], raw[2]);
        }

        private static int[] array(ArenaPoint point) {
            return point == null ? null : new int[]{point.x(), point.y(), point.z()};
        }

        private static List<int[]> arrays(List<ArenaPoint> points) {
            List<int[]> result = new ArrayList<>(points.size());
            for (ArenaPoint point : points) {
                result.add(array(point));
            }
            return result;
        }

        private static boolean isBlank(String value) {
            return value == null || value.isBlank();
        }
    }

    /** One intro camera pose, stored as an object so yaw and pitch survive too. */
    private static final class IntroData {
        double x;
        double y;
        double z;
        float yaw;
        float pitch;

        IntroData(double x, double y, double z, float yaw, float pitch) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }
}
