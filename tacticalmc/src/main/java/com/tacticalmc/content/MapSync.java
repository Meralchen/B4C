package com.tacticalmc.content;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.tacticalmc.TacticalMod;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The server's half of the GitHub content: downloads the map archives from the
 * repository's map folder into {@code config/tacticalmc/content/maps/} and any
 * arena definitions it finds there into {@code config/tacticalmc/arenas/}, so a
 * map published on GitHub becomes a world the operator can install and an arena
 * the controller can load without a rebuild.
 *
 * <p>Downloads are keyed by git blob SHA, so an unchanged folder costs one listing
 * request and no bodies, and {@code index.json} records what is on disk.
 */
public final class MapSync {
    public static final Set<String> ARCHIVE_EXTENSIONS = Set.of(".zip", ".rar");
    public static final Set<String> ARENA_EXTENSIONS = Set.of(".json");
    /** The same folder the map inbox uses; one constant keeps the two paths equal. */
    public static final String ARCHIVES_FOLDER = MapSetup.CONFIG_FOLDER;
    public static final String ARENAS_FOLDER = "tacticalmc/arenas";
    public static final String INDEX_FILE = "index.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * @param archives what happened to the map archives
     * @param arenas   what happened to the arena definitions
     * @param error    why the whole run failed, or null
     */
    public record Report(ContentSync.Result archives, ContentSync.Result arenas, String error) {
        public boolean clean() {
            return this.error == null && this.archives.clean() && this.arenas.clean();
        }

        public int total() {
            return this.archives.total() + this.arenas.total();
        }
    }

    private MapSync() {
    }

    /** True when the content config points somewhere usable. */
    public static boolean configured(String owner, String repo) {
        return owner != null && !owner.isBlank() && repo != null && !repo.isBlank();
    }

    /** A source for the archive extensions, or null when content is not configured. */
    public static ContentSource archiveSource(String owner, String repo, String ref) {
        return configured(owner, repo) ? new GitHubContent(owner, repo, ref, ARCHIVE_EXTENSIONS) : null;
    }

    /** A source for the arena-definition extension, or null when content is not configured. */
    public static ContentSource arenaSource(String owner, String repo, String ref) {
        return configured(owner, repo) ? new GitHubContent(owner, repo, ref, ARENA_EXTENSIONS) : null;
    }

    /**
     * Syncs both kinds of map content. Never throws: a map folder that moved or a
     * repository that is not public is reported, not fatal, because the mod is
     * still playable with its procedural arenas.
     */
    public static Report sync(ContentSource archives, ContentSource arenas, Path configDir, String mapsPath) {
        if (configDir == null) {
            return new Report(new ContentSync.Result(List.of(), List.of(), List.of("no config directory")),
                    new ContentSync.Result(List.of(), List.of(), List.of()), "no config directory");
        }
        String folder = mapsPath == null || mapsPath.isBlank() ? "maps" : mapsPath;
        Path archivesDir = configDir.resolve(ARCHIVES_FOLDER);
        Path arenasDir = configDir.resolve(ARENAS_FOLDER);
        ContentSync.Result archiveResult = archives == null
                ? new ContentSync.Result(List.of(), List.of(), List.of())
                : ContentSync.copy(archives, folder, archivesDir);
        ContentSync.Result arenaResult = arenas == null
                ? new ContentSync.Result(List.of(), List.of(), List.of())
                : ContentSync.copy(arenas, folder, arenasDir);
        Report report = new Report(archiveResult, arenaResult, null);
        writeIndex(configDir, report);
        return report;
    }

    /** Archive names already on disk, sorted, for the {@code /fps maps} listing. */
    public static List<String> localArchives(Path configDir) {
        List<String> names = new ArrayList<>();
        if (configDir == null) {
            return names;
        }
        Path directory = configDir.resolve(ARCHIVES_FOLDER);
        if (!Files.isDirectory(directory)) {
            return names;
        }
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> ContentIndex.hasExtension(name, ARCHIVE_EXTENSIONS))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(names::add);
        } catch (IOException e) {
            TacticalMod.LOGGER.warn("Could not list the synced maps in {}", directory, e);
        }
        return names;
    }

    /** Writes {@code index.json}; a failure is logged, not propagated. */
    private static void writeIndex(Path configDir, Report report) {
        Path directory = configDir.resolve(ARCHIVES_FOLDER);
        JsonObject json = new JsonObject();
        json.addProperty("fetchedAt", Instant.now().toString());
        json.addProperty("clean", report.clean());
        json.add("archives", names(report.archives()));
        json.add("arenas", names(report.arenas()));
        JsonArray failures = new JsonArray();
        report.archives().failed().forEach(failures::add);
        report.arenas().failed().forEach(failures::add);
        json.add("failures", failures);
        try {
            Files.createDirectories(directory);
            try (Writer writer = Files.newBufferedWriter(directory.resolve(INDEX_FILE), StandardCharsets.UTF_8)) {
                GSON.toJson(json, writer);
            }
        } catch (IOException e) {
            TacticalMod.LOGGER.warn("Could not write the map index in {}", directory, e);
        }
    }

    private static JsonArray names(ContentSync.Result result) {
        JsonArray array = new JsonArray();
        result.unchanged().stream().sorted(String.CASE_INSENSITIVE_ORDER).forEach(array::add);
        result.synced().stream().sorted(String.CASE_INSENSITIVE_ORDER).forEach(array::add);
        return array;
    }

    /** One line for the command output: what was written and what failed. */
    public static String describe(Report report) {
        if (report.error() != null) {
            return "Map sync failed: " + report.error();
        }
        String summary = "Map sync: " + report.archives().synced().size() + " archive(s) written, "
                + report.archives().unchanged().size() + " unchanged, "
                + report.arenas().synced().size() + " arena(s) written";
        if (!report.clean()) {
            List<String> failures = new ArrayList<>(report.archives().failed());
            failures.addAll(report.arenas().failed());
            summary += " - failed: " + String.join(", ", failures);
        }
        return summary;
    }

    /** Lower-case id for an arena definition file, e.g. {@code Chalet.json -> chalet}. */
    public static String arenaId(String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".json") ? lower.substring(0, lower.length() - 5) : lower;
    }
}
