package com.tacticalmc.content;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Copies the files of one remote folder into one local folder, downloading only
 * what is missing or whose blob SHA changed.
 *
 * <p>Each file is written to a temporary sibling and then moved into place, so an
 * interrupted sync cannot leave a half-written map or track behind. A failure on
 * one file does not abort the rest; the result records it.
 */
public final class ContentSync {
    /**
     * @param synced    names written this run
     * @param unchanged names already up to date
     * @param failed    names that could not be fetched, with the reason
     */
    public record Result(List<String> synced, List<String> unchanged, List<String> failed) {
        public boolean clean() {
            return this.failed.isEmpty();
        }

        public int total() {
            return this.synced.size() + this.unchanged.size();
        }
    }

    private ContentSync() {
    }

    public static Result copy(ContentSource source, String remotePath, Path localDirectory) {
        List<String> synced = new ArrayList<>();
        List<String> unchanged = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        try {
            Files.createDirectories(localDirectory);
        } catch (IOException e) {
            failed.add(localDirectory + ": " + e.getMessage());
            return new Result(synced, unchanged, failed);
        }
        List<ContentItem> items;
        try {
            items = source.list(remotePath);
        } catch (ContentException e) {
            failed.add(remotePath + ": " + e.getMessage());
            return new Result(synced, unchanged, failed);
        }
        for (ContentItem item : items) {
            String name = ContentIndex.safeName(item.name());
            if (name == null) {
                failed.add(item.name() + ": unsafe file name");
                continue;
            }
            Path target = localDirectory.resolve(name);
            if (ContentIndex.upToDate(target, item)) {
                unchanged.add(name);
                continue;
            }
            try {
                byte[] bytes = source.download(remotePath, item);
                Path temporary = localDirectory.resolve(name + ".part");
                Files.write(temporary, bytes);
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                synced.add(name);
            } catch (ContentException | IOException e) {
                failed.add(name + ": " + e.getMessage());
            }
        }
        return new Result(synced, unchanged, failed);
    }

    /** Downloads {@code item} straight into {@code directory}, replacing any copy. */
    public static Path fetch(ContentSource source, String remotePath, ContentItem item, Path directory)
            throws IOException, ContentException {
        Files.createDirectories(directory);
        Path target = directory.resolve(item.name());
        Files.write(target, source.download(remotePath, item));
        return target;
    }
}
