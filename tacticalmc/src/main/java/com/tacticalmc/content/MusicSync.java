package com.tacticalmc.content;

import com.tacticalmc.registry.ModRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The client's half of the GitHub content: downloads the {@code .ogg} tracks from
 * the repository's music folder into {@code config/tacticalmc/content/music/} and
 * rebuilds {@code resourcepacks/B4C-TaxtixleMC-Music.zip} from them.
 *
 * <p>Only Ogg Vorbis is accepted, because that is all the vanilla sound engine
 * plays; a folder of {@code .opus} or {@code .mp3} files syncs nothing and says so
 * in the log rather than shipping silence under a working id.
 */
public final class MusicSync {
    public static final Set<String> TRACK_EXTENSIONS = ContentIndex.AUDIO_EXTENSIONS;
    public static final String MUSIC_FOLDER = "tacticalmc/content/music";

    /**
     * @param tracks how many sound slots the pack fills
     * @param pack   the written pack, or null when there was nothing to build
     * @param error  why the sync failed, or null when it was clean
     */
    public record Result(int tracks, Path pack, String error) {
        public boolean clean() {
            return this.error == null;
        }
    }

    public static Result sync(ContentSource source, Path gameDirectory, String musicPath) {
        if (source == null || gameDirectory == null) {
            return new Result(0, null, "music sync is not configured");
        }
        String folder = musicPath == null || musicPath.isBlank() ? "music" : musicPath;
        Path musicDirectory = gameDirectory.resolve(MUSIC_FOLDER);
        ContentSync.Result copied = ContentSync.copy(source, folder, musicDirectory);
        List<String> tracks = localTracks(musicDirectory);
        if (tracks.isEmpty()) {
            return new Result(0, null, copied.clean()
                    ? "the music folder has no .ogg files Minecraft can play"
                    : String.join("; ", copied.failed()));
        }
        Path pack = gameDirectory.resolve("resourcepacks").resolve(MusicPack.FILE_NAME);
        try {
            int used = MusicPack.build(musicDirectory, tracks, pack, ModRegistries.MUSIC.size());
            return new Result(used, pack, used == 0 ? "no free music slots" : null);
        } catch (IOException e) {
            return new Result(0, null, "could not write " + pack.getFileName() + ": " + e.getMessage());
        }
    }

    /** Track names on disk, sorted so slot n is stable between syncs. */
    public static List<String> localTracks(Path musicDirectory) {
        List<String> tracks = new ArrayList<>();
        if (musicDirectory == null || !Files.isDirectory(musicDirectory)) {
            return tracks;
        }
        try (Stream<Path> files = Files.list(musicDirectory)) {
            files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> ContentIndex.hasExtension(name, TRACK_EXTENSIONS))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(tracks::add);
        } catch (IOException e) {
            return tracks;
        }
        return tracks;
    }

    private MusicSync() {
    }
}
