package com.fpscraft.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads authored arena points from config/fpscraft/arenas/&lt;name&gt;.json so a real
 * map can be imported instead of the generated chalet. The format is documented
 * in docs/07-ARENAS.md.
 */
public final class ArenaIO {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Arena load(MinecraftServer server, String name) throws IOException {
        Path path = dir(server).resolve(name + ".json");
        if (!Files.exists(path)) throw new IOException("No arena file at " + path);
        String json = Files.readString(path, StandardCharsets.UTF_8);
        JsonObject root = GSON.fromJson(json, JsonObject.class);
        Arena arena = new Arena();
        arena.name = root.has("name") ? root.get("name").getAsString() : name.toUpperCase();
        arena.mode = root.has("mode") ? root.get("mode").getAsString() : "HOSTAGE RESCUE";
        arena.center = pos(root.getAsJsonArray("center"));
        arena.floorY = arena.center.getY();
        arena.hostage = pos(root.getAsJsonArray("hostage"));
        arena.extraction = pos(root.getAsJsonArray("extraction"));
        arena.podium = pos(root.has("podium") ? root.getAsJsonArray("podium") : root.getAsJsonArray("extraction"));
        if (root.has("extractionRadius")) arena.extractionRadius = root.get("extractionRadius").getAsDouble();
        readSpawns(root.getAsJsonArray("alphaSpawns"), arena.alphaSpawns);
        readSpawns(root.getAsJsonArray("bravoSpawns"), arena.bravoSpawns);
        if (arena.alphaSpawns.isEmpty() || arena.bravoSpawns.isEmpty()) {
            throw new IOException("Arena " + name + " needs alphaSpawns and bravoSpawns");
        }
        return arena;
    }

    public static void saveSample(MinecraftServer server) throws IOException {
        Arena arena = new Arena();
        arena.name = "SAMPLE";
        arena.center = new BlockPos(0, 64, 0);
        arena.hostage = new BlockPos(0, 65, 0);
        arena.extraction = new BlockPos(17, 65, 0);
        arena.podium = new BlockPos(0, 65, 18);
        for (int i = 0; i < 6; i++) {
            arena.alphaSpawns.add(new BlockPos(-5 + i * 2, 65, 11));
            arena.bravoSpawns.add(new BlockPos(-5 + i * 2, 65, -11));
        }
        JsonObject root = new JsonObject();
        root.addProperty("name", arena.name);
        root.addProperty("mode", arena.mode);
        root.add("center", arr(arena.center));
        root.add("hostage", arr(arena.hostage));
        root.add("extraction", arr(arena.extraction));
        root.add("podium", arr(arena.podium));
        root.addProperty("extractionRadius", arena.extractionRadius);
        root.add("alphaSpawns", arrList(arena.alphaSpawns));
        root.add("bravoSpawns", arrList(arena.bravoSpawns));
        Path path = dir(server).resolve("sample.json");
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
    }

    public static Path dir(MinecraftServer server) {
        return server.getRunDirectory().toPath().resolve("config").resolve("fpscraft").resolve("arenas");
    }

    private static void readSpawns(JsonArray array, List<BlockPos> out) {
        if (array == null) return;
        for (int i = 0; i < array.size(); i++) out.add(pos(array.get(i).getAsJsonArray()));
    }

    private static BlockPos pos(JsonArray a) {
        return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    private static JsonArray arr(BlockPos p) {
        JsonArray a = new JsonArray();
        a.add(p.getX());
        a.add(p.getY());
        a.add(p.getZ());
        return a;
    }

    private static JsonArray arrList(List<BlockPos> list) {
        JsonArray a = new JsonArray();
        for (BlockPos p : list) a.add(arr(p));
        return a;
    }

    private ArenaIO() {
    }
}
