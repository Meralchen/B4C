package com.tacticalmc.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The pure half of the content sync: GitHub URLs, the listing parser, file-name
 * hygiene and the blob hash used to tell a stale download from a fresh one.
 *
 * <p>Nothing here touches the network, so every rule is testable on a server.
 */
public final class ContentIndex {
    public static final String RAW_HOST = "https://raw.githubusercontent.com";
    public static final String API_HOST = "https://api.github.com";
    /** What the vanilla sound engine can play: Ogg Vorbis, nothing else. */
    public static final Set<String> AUDIO_EXTENSIONS = Set.of(".ogg");

    /** Longest accepted file name; GitHub's limit is 255 bytes for a path segment. */
    private static final int MAX_NAME = 120;

    private ContentIndex() {
    }

    /** {@code https://api.github.com/repos/<owner>/<repo>/contents/<path>?ref=<ref>}. */
    public static String listingUrl(String owner, String repo, String ref, String path) {
        return API_HOST + "/repos/" + segment(owner) + "/" + segment(repo) + "/contents/"
                + encodePath(path) + "?ref=" + segment(ref);
    }

    /** {@code https://raw.githubusercontent.com/<owner>/<repo>/<ref>/<path>/<name>}. */
    public static String downloadUrl(String owner, String repo, String ref, String path, String name) {
        String prefix = RAW_HOST + "/" + segment(owner) + "/" + segment(repo) + "/" + segment(ref) + "/";
        String folder = path == null || path.isBlank() ? "" : encodePath(path) + "/";
        return prefix + folder + segment(name);
    }

    /**
     * Parses a GitHub contents listing (a JSON array of entries) into the files
     * whose extension is wanted. Entries that are directories, hidden, too large
     * for the name limit, or missing a valid SHA are dropped rather than guessed
     * at.
     */
    public static List<ContentItem> parse(String json, Set<String> extensions) {
        List<ContentItem> items = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return items;
        }
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonArray()) {
            return items;
        }
        JsonArray array = root.getAsJsonArray();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            if (entry.has("type") && !"file".equals(entry.get("type").getAsString())) {
                continue;
            }
            String rawName = entry.has("name") ? entry.get("name").getAsString() : "";
            String name = safeName(rawName);
            if (name == null || !hasExtension(name, extensions)) {
                continue;
            }
            String sha = entry.has("sha") ? entry.get("sha").getAsString().toLowerCase(Locale.ROOT) : "";
            if (!isSha(sha)) {
                continue;
            }
            long size = entry.has("size") && entry.get("size").isJsonPrimitive()
                    ? entry.get("size").getAsLong() : -1L;
            items.add(new ContentItem(name, size, sha));
        }
        items.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return items;
    }

    /**
     * A file name that is safe to write into a content folder, or null when the
     * name could escape it or is not a plain file name.
     */
    public static String safeName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.trim();
        if (name.isEmpty() || name.length() > MAX_NAME) {
            return null;
        }
        if (name.startsWith(".") || name.endsWith(".") || name.contains("..")) {
            return null;
        }
        for (int index = 0; index < name.length(); index++) {
            char character = name.charAt(index);
            boolean allowed = character >= 'a' && character <= 'z'
                    || character >= 'A' && character <= 'Z'
                    || character >= '0' && character <= '9'
                    || character == ' ' || character == '_' || character == '-' || character == '.'
                    || character == '(' || character == ')' || character == '[' || character == ']';
            if (!allowed) {
                return null;
            }
        }
        return name;
    }

    /** True when {@code name} ends in one of {@code extensions} (lowercase, with dot). */
    public static boolean hasExtension(String name, Set<String> extensions) {
        if (extensions == null || extensions.isEmpty()) {
            return true;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : extensions) {
            if (lower.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The git blob SHA-1 of these bytes: {@code sha1("blob <size>\0" + bytes)}.
     * GitHub reports the same value for a file, which is what lets a local copy
     * be compared without downloading it again.
     */
    public static String blobSha(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            digest.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
            digest.update(bytes);
            return hex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 is required by the JDK", e);
        }
    }

    /** True when the file exists and its blob SHA matches the remote item. */
    public static boolean upToDate(Path local, ContentItem item) {
        if (local == null || item == null || item.sha() == null || !Files.isRegularFile(local)) {
            return false;
        }
        try {
            return item.sha().equals(blobSha(Files.readAllBytes(local)));
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isSha(String value) {
        if (value.length() != 40) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!(character >= '0' && character <= '9') && !(character >= 'a' && character <= 'f')) {
                return false;
            }
        }
        return true;
    }

    private static String encodePath(String path) {
        String trimmed = path == null ? "" : path.replace('\\', '/').replaceAll("^/+|/+$", "");
        if (trimmed.isEmpty()) {
            return "";
        }
        String[] parts = trimmed.split("/");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (builder.length() > 0) {
                builder.append('/');
            }
            builder.append(segment(part));
        }
        return builder.toString();
    }

    private static String segment(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    private static String hex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(Character.forDigit((value >> 4) & 0xF, 16));
            builder.append(Character.forDigit(value & 0xF, 16));
        }
        return builder.toString();
    }
}
