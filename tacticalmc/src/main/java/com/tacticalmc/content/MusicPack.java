package com.tacticalmc.content;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Turns the downloaded tracks into a resource pack the vanilla sound engine can
 * actually play: {@code music_1..music_n} are fixed sound ids registered by the
 * mod, and each one points at a streamed copy of a synced file.
 *
 * <p>The pack id is not invented per download - slot n always means the nth track
 * in sorted order - so a re-sync only replaces the audio behind the same ids.
 */
public final class MusicPack {
    /** Pack format of Minecraft 1.20.1. */
    public static final int PACK_FORMAT = 15;
    public static final String FILE_NAME = "B4C-TaxtixleMC-Music.zip";

    /**
     * Writes the pack and returns how many slots it fills: the smaller of the
     * slot count and the track count.
     */
    public static int build(Path musicDirectory, List<String> tracks, Path packFile, int slots)
            throws IOException {
        int used = Math.min(Math.max(slots, 0), tracks == null ? 0 : tracks.size());
        if (used == 0) {
            return 0;
        }
        Files.createDirectories(packFile.getParent());
        JsonObject sounds = new JsonObject();
        for (int index = 0; index < used; index++) {
            String file = tracks.get(index);
            String base = file.toLowerCase().endsWith(".ogg")
                    ? file.substring(0, file.length() - 4) : file;
            JsonObject entry = new JsonObject();
            JsonArray variants = new JsonArray();
            JsonObject variant = new JsonObject();
            variant.addProperty("name", "tacticalmc:music/" + base);
            variant.addProperty("stream", true);
            variants.add(variant);
            entry.add("sounds", variants);
            entry.addProperty("replace", false);
            sounds.add("music_" + (index + 1), entry);
        }
        JsonObject meta = new JsonObject();
        JsonObject pack = new JsonObject();
        pack.addProperty("pack_format", PACK_FORMAT);
        pack.addProperty("description", "B4C TaxtixleMC streamed music, generated from the GitHub content folder");
        meta.add("pack", pack);

        try (OutputStream out = Files.newOutputStream(packFile);
             ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            writeJson(zip, "pack.mcmeta", meta);
            writeJson(zip, "assets/tacticalmc/sounds.json", sounds);
            for (int index = 0; index < used; index++) {
                String file = tracks.get(index);
                Path source = musicDirectory.resolve(file);
                zip.putNextEntry(new ZipEntry("assets/tacticalmc/sounds/music/" + file));
                Files.copy(source, zip);
                zip.closeEntry();
            }
        }
        return used;
    }

    private static void writeJson(ZipOutputStream zip, String name, JsonObject json) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        Writer writer = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
        new GsonBuilder().setPrettyPrinting().create().toJson(json, writer);
        writer.flush();
        zip.closeEntry();
    }

    private MusicPack() {
    }
}
