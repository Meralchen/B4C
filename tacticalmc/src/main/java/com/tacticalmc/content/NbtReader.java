package com.tacticalmc.content;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.zip.GZIPInputStream;

/**
 * Reads the few fields of a world's {@code level.dat} the installer needs: the
 * level name and the spawn point, so a downloaded map becomes an arena anchored
 * where the map actually starts.
 *
 * <p>This is a deliberately small NBT reader - it walks the tags, keeps ints and
 * strings by name and skips everything else - rather than a general NBT library,
 * because the installer must not add a dependency to the mod for three numbers.
 */
public final class NbtReader {
    private static final int TAG_END = 0;
    private static final int TAG_BYTE = 1;
    private static final int TAG_SHORT = 2;
    private static final int TAG_INT = 3;
    private static final int TAG_LONG = 4;
    private static final int TAG_FLOAT = 5;
    private static final int TAG_DOUBLE = 6;
    private static final int TAG_BYTE_ARRAY = 7;
    private static final int TAG_STRING = 8;
    private static final int TAG_LIST = 9;
    private static final int TAG_COMPOUND = 10;
    private static final int TAG_INT_ARRAY = 11;
    private static final int TAG_LONG_ARRAY = 12;
    private static final int MAX_DEPTH = 16;
    private static final int MAX_LIST = 4096;

    /**
     * What the installer takes from a level: its name and its spawn block.
     *
     * <p>{@code hasSpawn} is false for the worlds that do not record one - a map
     * saved without a spawn point has no coordinates to read, and the installer
     * falls back to an operator-supplied point or the world origin.
     */
    public record LevelData(String name, boolean hasSpawn, int spawnX, int spawnY, int spawnZ) {
    }

    private NbtReader() {
    }

    public static Optional<LevelData> read(Path levelDat) {
        if (levelDat == null || !Files.isRegularFile(levelDat)) {
            return Optional.empty();
        }
        Map<String, Object> values = new HashMap<>();
        try (InputStream file = Files.newInputStream(levelDat);
             InputStream gzip = new BufferedInputStream(maybeGzip(file));
             DataInputStream in = new DataInputStream(gzip)) {
            int type = in.readUnsignedByte();
            if (type != TAG_COMPOUND) {
                return Optional.empty();
            }
            in.readUTF();
            readCompound(in, values, 0);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
        Object name = values.get("LevelName");
        String label = name instanceof String text && !text.isBlank() ? text : levelDat.getParent().getFileName().toString();
        Integer x = intValue(values, "SpawnX");
        Integer y = intValue(values, "SpawnY");
        Integer z = intValue(values, "SpawnZ");
        if (x == null || y == null || z == null) {
            return Optional.of(new LevelData(label, false, 0, 64, 0));
        }
        return Optional.of(new LevelData(label, true, x, y, z));
    }

    private static InputStream maybeGzip(InputStream file) throws IOException {
        BufferedInputStream buffer = new BufferedInputStream(file);
        buffer.mark(2);
        int first = buffer.read();
        int second = buffer.read();
        buffer.reset();
        return first == 0x1F && second == 0x8B ? new GZIPInputStream(buffer) : buffer;
    }

    private static void readCompound(DataInputStream in, Map<String, Object> values, int depth) throws IOException {
        if (depth > MAX_DEPTH) {
            throw new IOException("level.dat nests deeper than " + MAX_DEPTH);
        }
        while (true) {
            int type = in.readUnsignedByte();
            if (type == TAG_END) {
                return;
            }
            String name = in.readUTF();
            switch (type) {
                case TAG_INT -> values.putIfAbsent(name, in.readInt());
                case TAG_STRING -> values.putIfAbsent(name, in.readUTF());
                case TAG_COMPOUND -> readCompound(in, values, depth + 1);
                default -> skip(in, type);
            }
        }
    }

    private static void skip(DataInputStream in, int type) throws IOException {
        switch (type) {
            case TAG_END -> {
                // nothing to skip
            }
            case TAG_COMPOUND -> {
                while (true) {
                    int child = in.readUnsignedByte();
                    if (child == TAG_END) {
                        return;
                    }
                    in.readUTF();
                    skip(in, child);
                }
            }
            case TAG_BYTE -> in.readByte();
            case TAG_SHORT -> in.readShort();
            case TAG_INT, TAG_FLOAT -> in.readInt();
            case TAG_LONG, TAG_DOUBLE -> in.readLong();
            case TAG_BYTE_ARRAY -> in.skipNBytes(in.readInt());
            case TAG_INT_ARRAY -> in.skipNBytes(4L * in.readInt());
            case TAG_LONG_ARRAY -> in.skipNBytes(8L * in.readInt());
            case TAG_STRING -> in.readUTF();
            case TAG_LIST -> {
                int element = in.readUnsignedByte();
                int length = in.readInt();
                if (length < 0 || length > MAX_LIST) {
                    throw new EOFException("list length " + length + " is out of range");
                }
                for (int index = 0; index < length; index++) {
                    skip(in, element);
                }
            }
            default -> throw new IOException("unknown NBT tag " + type);
        }
    }

    private static Integer intValue(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value instanceof Integer number ? number : null;
    }
}
