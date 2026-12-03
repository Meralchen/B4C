package com.tacticalmc.matchmaking;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacticalmc.arena.MapCatalog;
import com.tacticalmc.config.ModConfigs;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The maps the coordinator says are ready, fetched from its public
 * {@code /health} endpoint. The lobby lists exactly these plus a RANDOM card;
 * a map whose boot check failed never appears, so the chooser cannot promise a
 * world no game server loaded.
 *
 * <p>The fetch is one short request on a daemon thread. Until it answers the
 * list holds only RANDOM, which always works because the coordinator falls back
 * to its own rotation.
 */
@Environment(EnvType.CLIENT)
public final class ClientReadyMaps {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-ready-maps");
    public static final MapCatalog.Entry RANDOM = new MapCatalog.Entry("", "RANDOM MAP");

    private static volatile List<MapCatalog.Entry> entries = List.of(RANDOM);
    private static volatile boolean fetched;
    private static volatile boolean fetching;
    private static volatile long lastFetchAt;
    /** Maps boot one after another, so a lobby that opened early asks again. */
    private static final long REFRESH_MILLIS = 2000L;

    private ClientReadyMaps() {
    }

    public static List<MapCatalog.Entry> entries() {
        return entries;
    }

    public static List<String> ids() {
        return entries.stream().map(MapCatalog.Entry::id).toList();
    }

    public static String displayName(String id) {
        if (id == null || id.isBlank()) {
            return RANDOM.name();
        }
        for (MapCatalog.Entry entry : entries) {
            if (entry.id().equalsIgnoreCase(id.trim())) {
                return entry.name();
            }
        }
        return MapCatalog.displayName(id);
    }

    /** True once the coordinator answered; the cards only say READY after this. */
    public static boolean fetched() {
        return fetched;
    }


    public static synchronized void refresh() {
        long now = System.currentTimeMillis();
        if (fetching || (fetched && now - lastFetchAt < REFRESH_MILLIS)) {
            return;
        }
        lastFetchAt = now;
        fetching = true;
        Thread thread = new Thread(ClientReadyMaps::fetch, "tacticalmc-ready-maps");
        thread.setDaemon(true);
        thread.start();
    }

    private static void fetch() {
        try {
            ModConfigs.Config config = ModConfigs.get();
            // The coordinator lives on the server the player joined; using the
            // configured host would break every player who is not on localhost.
            String host = config.matchmakingHost;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.getCurrentServerEntry() != null) {
                String address = client.getCurrentServerEntry().address;
                if (address != null && !address.isBlank()) {
                    host = address.contains(":")
                            ? address.substring(0, address.indexOf(':'))
                            : address;
                }
            }
            URL url = new URL("http://" + host + ":"
                    + config.matchmakingPort + "/health");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(1500);
            connection.setReadTimeout(1500);
            connection.setRequestMethod("GET");
            if (connection.getResponseCode() != 200) {
                return;
            }
            String body = new String(connection.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8);
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            JsonElement rawMaps = json.get("maps");
            List<MapCatalog.Entry> ready = new ArrayList<>();
            ready.add(RANDOM);
            if (rawMaps != null && rawMaps.isJsonArray()) {
                JsonArray maps = rawMaps.getAsJsonArray();
                for (JsonElement element : maps) {
                    String id = element.getAsString();
                    for (MapCatalog.Entry entry : MapCatalog.ENTRIES) {
                        if (entry.id().equalsIgnoreCase(id) && !ready.contains(entry)) {
                            ready.add(entry);
                        }
                    }
                }
            }
            List<String> before = ids();
            entries = List.copyOf(ready);
            if (!ids().equals(before)) {
                // Once per change: the lobby asks every two seconds while maps
                // finish their boot checks, and a line per poll filled logs.
                LOGGER.info("ready maps: {}", ready.stream().map(MapCatalog.Entry::name).toList());
            }
            fetched = true;
            lastFetchAt = System.currentTimeMillis();
        } catch (Exception error) {
            LOGGER.warn("ready-map fetch failed: {}", error.toString());
        } finally {
            fetching = false;
        }
    }
}
