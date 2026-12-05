package com.tacticalmc.admin;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A small, safe editor for {@code server.properties}.
 *
 * <p>Minecraft rewrites this file on its own schedule, so the console must not
 * round-trip it through a generic properties store: comments and the operator's
 * ordering would be lost, and a half-written file can stop the server from
 * booting. Instead every edit replaces or appends a single {@code key=value}
 * line in place, keeping everything else byte-for-byte.
 *
 * <p>Only a whitelist of gameplay keys is editable through the web console;
 * {@code level-name} and the ports belong to the launch scripts and are changed
 * there.
 */
public final class ServerProperties {
    /** Editable key to the rule its value must satisfy. */
    private static final Map<String, Rule> RULES = new LinkedHashMap<>();

    static {
        RULES.put("motd", new Rule("text", 1, 200));
        RULES.put("max-players", new Rule("int", 1, 200));
        RULES.put("view-distance", new Rule("int", 2, 32));
        RULES.put("simulation-distance", new Rule("int", 2, 32));
        RULES.put("online-mode", new Rule("bool", 0, 0));
        RULES.put("pvp", new Rule("bool", 0, 0));
        RULES.put("hardcore", new Rule("bool", 0, 0));
        RULES.put("allow-flight", new Rule("bool", 0, 0));
        RULES.put("enable-command-block", new Rule("bool", 0, 0));
        RULES.put("white-list", new Rule("bool", 0, 0));
        RULES.put("enforce-secure-profile", new Rule("bool", 0, 0));
        RULES.put("spawn-protection", new Rule("int", 0, 64));
        RULES.put("player-idle-timeout", new Rule("int", 0, 1440));
        RULES.put("difficulty", new Rule("choice", 0, 0, "peaceful", "easy", "normal", "hard"));
        RULES.put("gamemode", new Rule("choice", 0, 0, "survival", "creative", "adventure", "spectator"));
        RULES.put("op-permission-level", new Rule("int", 1, 4));
    }

    private ServerProperties() {
    }

    /** Editable keys in the order the console shows them. */
    public static List<String> keys() {
        return List.copyOf(RULES.keySet());
    }

    /** Reads every key, in file order; a missing file is an empty map. */
    public static Map<String, String> read(Path file) {
        Map<String, String> values = new LinkedHashMap<>();
        if (file == null || Files.notExists(file)) {
            return values;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
                    continue;
                }
                int equals = trimmed.indexOf('=');
                if (equals <= 0) {
                    continue;
                }
                values.put(trimmed.substring(0, equals).trim(), trimmed.substring(equals + 1).trim());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return values;
    }

    /**
     * Applies {@code changes} and rewrites only the lines they name.
     *
     * @throws IllegalArgumentException when a key is not editable or a value is invalid
     */
    public static Map<String, String> apply(Path file, Map<String, String> changes) {
        if (file == null) {
            throw new IllegalArgumentException("server.properties is not available");
        }
        if (changes == null || changes.isEmpty()) {
            return read(file);
        }
        Map<String, String> clean = new LinkedHashMap<>();
        for (Map.Entry<String, String> change : changes.entrySet()) {
            String key = change.getKey() == null ? "" : change.getKey().trim().toLowerCase(Locale.ROOT);
            Rule rule = RULES.get(key);
            if (rule == null) {
                throw new IllegalArgumentException("'" + change.getKey() + "' is not editable here");
            }
            String value = rule.validate(change.getValue());
            clean.put(key, value);
        }

        List<String> lines;
        try {
            lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8))
                    : new ArrayList<>();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<String> done = new ArrayList<>();
        for (String line : lines) {
            String trimmed = line.trim();
            int equals = trimmed.indexOf('=');
            String key = equals > 0 && !trimmed.startsWith("#") && !trimmed.startsWith("!")
                    ? trimmed.substring(0, equals).trim().toLowerCase(Locale.ROOT) : "";
            if (!key.isEmpty() && clean.containsKey(key)) {
                done.add(key + "=" + clean.remove(key));
            } else {
                done.add(line);
            }
        }
        for (Map.Entry<String, String> left : clean.entrySet()) {
            done.add(left.getKey() + "=" + left.getValue());
        }
        write(file, done);
        return read(file);
    }

    private static void write(Path file, List<String> lines) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temp, lines, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** How one editable value is checked. */
    private record Rule(String kind, int min, int max, String... choices) {
        String validate(String raw) {
            String value = raw == null ? "" : raw.trim();
            switch (this.kind) {
                case "int" -> {
                    int number;
                    try {
                        number = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("expected a number in " + this.min + ".." + this.max);
                    }
                    if (number < this.min || number > this.max) {
                        throw new IllegalArgumentException("expected a number in " + this.min + ".." + this.max);
                    }
                    return Integer.toString(number);
                }
                case "bool" -> {
                    String lower = value.toLowerCase(Locale.ROOT);
                    if (!lower.equals("true") && !lower.equals("false")) {
                        throw new IllegalArgumentException("expected true or false");
                    }
                    return lower;
                }
                case "choice" -> {
                    String lower = value.toLowerCase(Locale.ROOT);
                    for (String choice : this.choices) {
                        if (choice.equals(lower)) {
                            return lower;
                        }
                    }
                    throw new IllegalArgumentException("expected one of " + String.join(", ", this.choices));
                }
                default -> {
                    // One line only: a newline would inject a second property.
                    String oneLine = value.replace('\r', ' ').replace('\n', ' ');
                    if (oneLine.length() < this.min || oneLine.length() > this.max) {
                        throw new IllegalArgumentException(
                                "expected " + this.min + ".." + this.max + " characters");
                    }
                    return oneLine;
                }
            }
        }
    }
}
