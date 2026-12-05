package com.tacticalmc.admin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaIO;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.arena.MapCatalog;
import com.tacticalmc.content.MapInstaller;
import com.tacticalmc.match.Team;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The local admin console's HTTP API: one JSON handler behind {@code /admin/api}.
 *
 * <p>It is the operator's side of the lobby — start and close rounds, see the
 * queue and the rounds already played, ban a player, edit the server properties
 * and the matchmaking config, manage maps and their spawn points, read the log
 * and the JVM state. The lobby owns the live queue and matches, so those reach
 * this class through {@link Host}; everything persistent is a file this class
 * owns.
 *
 * <p>No Minecraft or Netty types here: the coordinator hands in plain JSON, so
 * the whole surface is testable with a fake host and a temporary directory.
 */
public final class AdminApi {
    /** The page itself; served next to {@code /admin/api}. */
    public static final String PAGE_PATH = "/admin";
    public static final String API_PREFIX = "/admin/api";

    private static final int MAX_BODY = 64 * 1024;
    private static final int MAX_LOG_LINES = 2000;
    private static final int DEFAULT_LOG_LINES = 200;
    private static final Set<String> EDITABLE_CONFIG = Set.of(
            "minPlayersToStart", "queueTimeoutSeconds", "publicHost", "gamePort",
            "matchmakingPort", "matchmakingHost");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Host host;
    private final AdminState state;
    private final Path configDir;
    private final Path serverDir;

    /** What the lobby can tell the console about its live state. */
    public interface Host {
        JsonObject lobbyHealth();

        /** One row per queued player: player, uuid, map, seconds. */
        List<JsonObject> queuedPlayers();

        /** One row per live round: matchId, mapId, port, players, startedAt. */
        List<JsonObject> liveMatches();

        /** Deals a round from the queue; returns the new match id. */
        String startRound(String mapId);

        boolean endRound(String matchId);

        boolean kick(String player);

        int clearQueue();
    }

    public record Request(String method, String path, Map<String, String> query, String body) {
    }

    public record Response(int status, String contentType, String body) {
        public static Response json(int status, JsonObject body) {
            return new Response(status, "application/json; charset=utf-8", GSON.toJson(body));
        }
    }

    public AdminApi(Host host, AdminState state, Path configDir, Path serverDir) {
        this.host = host;
        this.state = state;
        this.configDir = configDir;
        this.serverDir = serverDir;
    }

    /** Routes one API call. Never throws: failures become JSON responses. */
    public Response handle(Request request) {
        try {
            return route(request);
        } catch (BadRequest e) {
            return error(400, e.getMessage());
        } catch (IllegalArgumentException e) {
            return error(400, e.getMessage());
        } catch (UncheckedIOException | IOException e) {
            return error(500, e.getMessage() == null ? "I/O error" : e.getMessage());
        } catch (RuntimeException e) {
            return error(500, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private Response route(Request request) throws IOException {
        String path = request.path() == null ? "" : request.path();
        if (!path.startsWith(API_PREFIX)) {
            return error(404, "unknown path " + path);
        }
        String route = path.substring(API_PREFIX.length());
        String method = request.method() == null ? "GET" : request.method().toUpperCase(Locale.ROOT);

        if (route.equals("/state")) {
            return require(method, "GET", this::stateJson);
        }
        if (route.equals("/rounds/start")) {
            return require(method, "POST", () -> startRound(body(request)));
        }
        if (route.equals("/rounds/end")) {
            return require(method, "POST", () -> endRound(body(request)));
        }
        if (route.equals("/queue/kick")) {
            return require(method, "POST", () -> kick(body(request)));
        }
        if (route.equals("/queue/clear")) {
            return require(method, "POST", this::clearQueue);
        }
        if (route.equals("/bans")) {
            if (method.equals("POST")) {
                return addBan(body(request));
            }
            if (method.equals("DELETE")) {
                return removeBan(request);
            }
            return error(405, "GET/POST/DELETE /admin/api/bans");
        }
        if (route.equals("/server")) {
            return require(method, "GET", this::serverJson);
        }
        if (route.equals("/server/properties")) {
            return require(method, "POST", () -> editProperties(body(request)));
        }
        if (route.equals("/server/config")) {
            return require(method, "POST", () -> editConfig(body(request)));
        }
        if (route.equals("/maps")) {
            return require(method, "GET", this::mapsJson);
        }
        if (route.equals("/maps/install")) {
            return require(method, "POST", () -> installMap(body(request)));
        }
        if (route.startsWith("/maps/") && route.endsWith("/arena")) {
            String id = route.substring("/maps/".length(), route.length() - "/arena".length());
            return require(method, "POST", () -> editArena(id, body(request)));
        }
        if (route.equals("/logs")) {
            return require(method, "GET", () -> logsJson(request));
        }
        if (route.equals("/debug")) {
            return require(method, "GET", this::debugJson);
        }
        return error(404, "unknown path " + path);
    }

    // ------------------------------------------------------------------- state

    private Response stateJson() throws IOException {
        JsonObject json = new JsonObject();
        json.add("lobby", this.host.lobbyHealth());
        json.add("queue", array(this.host.queuedPlayers()));
        json.add("matches", array(this.host.liveMatches()));
        json.add("rounds", roundsJson());
        json.add("bans", bansJson());
        json.add("maps", mapsArray());
        json.add("server", serverSummary());
        json.add("debug", debugObject());
        JsonArray archives = new JsonArray();
        for (String archive : MapInstaller.archives(this.configDir)) {
            archives.add(archive);
        }
        json.add("archives", archives);
        return Response.json(200, json);
    }

    private JsonArray roundsJson() {
        JsonArray rows = new JsonArray();
        for (AdminState.Round round : this.state.rounds()) {
            JsonObject row = new JsonObject();
            row.addProperty("matchId", round.matchId);
            row.addProperty("mapId", round.mapId);
            row.addProperty("mapName", MapCatalog.displayName(round.mapId));
            row.addProperty("startedAt", round.startedAt);
            row.addProperty("endedAt", round.endedAt);
            row.addProperty("status", round.status);
            row.addProperty("durationSeconds", round.endedAt == 0L
                    ? (System.currentTimeMillis() - round.startedAt) / 1000L
                    : (round.endedAt - round.startedAt) / 1000L);
            JsonArray players = new JsonArray();
            for (AdminState.RoundPlayer player : round.players) {
                JsonObject entry = new JsonObject();
                entry.addProperty("name", player.name);
                entry.addProperty("uuid", player.uuid);
                entry.addProperty("team", player.team);
                players.add(entry);
            }
            row.add("players", players);
            rows.add(row);
        }
        return rows;
    }

    private JsonArray bansJson() {
        JsonArray rows = new JsonArray();
        for (AdminState.Ban ban : this.state.bans()) {
            JsonObject row = new JsonObject();
            row.addProperty("id", ban.id);
            row.addProperty("player", ban.player);
            row.addProperty("reason", ban.reason);
            row.addProperty("createdAt", ban.createdAt);
            rows.add(row);
        }
        return rows;
    }

    // ------------------------------------------------------------------ rounds

    private Response startRound(JsonObject body) {
        String map = string(body, "map", "");
        String matchId = this.host.startRound(map);
        if (matchId == null) {
            return error(409, "No round could be started: the queue is empty, the map is "
                    + "not live, or every game server is busy.");
        }
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        json.addProperty("matchId", matchId);
        json.addProperty("map", map);
        return Response.json(200, json);
    }

    private Response endRound(JsonObject body) {
        String matchId = required(body, "matchId");
        boolean ended = this.host.endRound(matchId);
        JsonObject json = new JsonObject();
        json.addProperty("ok", ended);
        if (!ended) {
            json.addProperty("message", "No live match with that id.");
        }
        return Response.json(ended ? 200 : 404, json);
    }

    private Response kick(JsonObject body) {
        String player = required(body, "player");
        boolean kicked = this.host.kick(player);
        JsonObject json = new JsonObject();
        json.addProperty("ok", kicked);
        if (!kicked) {
            json.addProperty("message", "That player is not in the queue.");
        }
        return Response.json(kicked ? 200 : 404, json);
    }

    private Response clearQueue() {
        int removed = this.host.clearQueue();
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        json.addProperty("removed", removed);
        return Response.json(200, json);
    }

    // -------------------------------------------------------------------- bans

    private Response addBan(JsonObject body) {
        String player = required(body, "player");
        String reason = string(body, "reason", "");
        AdminState.Ban ban = this.state.ban(player, reason);
        if (ban == null) {
            return error(400, "a player name or uuid is required");
        }
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        json.addProperty("player", ban.player);
        json.addProperty("reason", ban.reason);
        json.addProperty("banned", this.state.bans().size());
        return Response.json(200, json);
    }

    private Response removeBan(Request request) {
        String player = request.query().getOrDefault("player", "");
        if (player.isBlank()) {
            return error(400, "player is required");
        }
        int removed = this.state.unban(player);
        JsonObject json = new JsonObject();
        json.addProperty("ok", removed > 0);
        json.addProperty("removed", removed);
        return Response.json(removed > 0 ? 200 : 404, json);
    }

    // ------------------------------------------------------------------ server

    private Response serverJson() throws IOException {
        JsonObject json = new JsonObject();
        json.add("properties", propertiesJson());
        json.add("config", configJson());
        JsonArray editable = new JsonArray();
        ServerProperties.keys().forEach(editable::add);
        json.add("editableProperties", editable);
        json.addProperty("propertiesFile", pathText(propertiesFile()));
        json.addProperty("configFile", pathText(configFile()));
        json.addProperty("note", "Port and player-count changes are read when the server starts.");
        return Response.json(200, json);
    }

    private JsonObject serverSummary() throws IOException {
        JsonObject json = new JsonObject();
        json.add("properties", propertiesJson());
        json.add("config", configJson());
        return json;
    }

    private JsonObject propertiesJson() throws IOException {
        JsonObject json = new JsonObject();
        Map<String, String> values = ServerProperties.read(propertiesFile());
        for (Map.Entry<String, String> entry : values.entrySet()) {
            json.addProperty(entry.getKey(), entry.getValue());
        }
        return json;
    }

    private Response editProperties(JsonObject body) throws IOException {
        Map<String, String> changes = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : body.entrySet()) {
            changes.put(entry.getKey(), entry.getValue().isJsonNull()
                    ? "" : entry.getValue().getAsString());
        }
        Map<String, String> values = ServerProperties.apply(propertiesFile(), changes);
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        json.addProperty("changed", changes.size());
        json.addProperty("restartRequired", true);
        json.addProperty("message", "Saved server.properties. Restart the map servers to apply it.");
        JsonObject saved = new JsonObject();
        values.forEach(saved::addProperty);
        json.add("properties", saved);
        return Response.json(200, json);
    }

    private JsonObject configJson() throws IOException {
        JsonObject config = readConfig();
        // The ticket secret must never leave the server, not even on loopback.
        boolean secretSet = config.has("matchmakingSecret")
                && !config.get("matchmakingSecret").getAsString().isBlank();
        JsonObject shown = config.deepCopy();
        shown.remove("matchmakingSecret");
        shown.addProperty("matchmakingSecret", secretSet ? "(set)" : "(generated on start)");
        return shown;
    }

    private Response editConfig(JsonObject body) throws IOException {
        JsonObject config = readConfig();
        JsonObject applied = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : body.entrySet()) {
            String key = entry.getKey();
            if (!EDITABLE_CONFIG.contains(key)) {
                throw new BadRequest("'" + key + "' is not editable here");
            }
            JsonElement value = entry.getValue();
            switch (key) {
                case "minPlayersToStart" -> applied.addProperty(key,
                        clamp(intValue(value, key), 1, 12));
                case "queueTimeoutSeconds" -> applied.addProperty(key,
                        clamp(intValue(value, key), 5, 600));
                case "gamePort", "matchmakingPort" -> applied.addProperty(key,
                        clamp(intValue(value, key), 1, 65535));
                default -> {
                    String text = value.getAsString().trim();
                    if (text.isEmpty() || text.length() > 255) {
                        throw new BadRequest(key + " must be 1..255 characters");
                    }
                    applied.addProperty(key, text);
                }
            }
        }
        for (Map.Entry<String, JsonElement> entry : applied.entrySet()) {
            config.add(entry.getKey(), entry.getValue());
        }
        writeConfig(config);
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        json.addProperty("restartRequired", true);
        json.addProperty("message", "Saved config/tacticalmc.json. Restart the lobby to apply it.");
        json.add("config", configJson());
        return Response.json(200, json);
    }

    private JsonObject readConfig() throws IOException {
        Path file = configFile();
        if (Files.notExists(file)) {
            return new JsonObject();
        }
        String text = Files.readString(file, StandardCharsets.UTF_8);
        try {
            JsonElement parsed = JsonParser.parseString(text);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        } catch (JsonParseException e) {
            throw new IOException("config/tacticalmc.json is not valid JSON", e);
        }
    }

    private void writeConfig(JsonObject config) throws IOException {
        Path file = configFile();
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, GSON.toJson(config) + "\n", StandardCharsets.UTF_8);
    }

    // -------------------------------------------------------------------- maps

    private Response mapsJson() throws IOException {
        JsonObject json = new JsonObject();
        json.add("maps", mapsArray());
        JsonArray archives = new JsonArray();
        for (String archive : MapInstaller.archives(this.configDir)) {
            archives.add(archive);
        }
        json.add("archives", archives);
        return Response.json(200, json);
    }

    private JsonArray mapsArray() throws IOException {
        List<String> ids = new ArrayList<>(MapCatalog.ids());
        for (String id : arenaIds()) {
            if (!ids.contains(id)) {
                ids.add(id);
            }
        }
        Set<String> live = new java.util.HashSet<>();
        for (JsonObject match : this.host.liveMatches()) {
            if (match.has("mapId")) {
                live.add(match.get("mapId").getAsString());
            }
        }
        JsonArray rows = new JsonArray();
        for (String id : ids) {
            JsonObject row = new JsonObject();
            row.addProperty("id", id);
            row.addProperty("name", MapCatalog.displayName(id));
            row.addProperty("ready", Files.isRegularFile(readyMarker(id)));
            row.addProperty("live", live.contains(id));
            Path file = arenaFile(id);
            row.addProperty("arenaFile", "config/" + ArenaIO.FOLDER + "/" + id + ".json");
            Arena arena = ArenaIO.loadEditable(file).orElse(null);
            if (arena == null) {
                row.addProperty("present", false);
                row.add("issues", new JsonArray());
                row.addProperty("checked", false);
            } else {
                row.addProperty("present", true);
                row.addProperty("checked", arena.checked());
                row.add("arena", arenaJson(arena));
                JsonArray issues = new JsonArray();
                arena.setupIssues().forEach(issues::add);
                row.add("issues", issues);
                row.addProperty("playable", arena.isReady());
            }
            rows.add(row);
        }
        return rows;
    }

    private JsonObject arenaJson(Arena arena) {
        JsonObject json = new JsonObject();
        json.addProperty("id", arena.id());
        json.addProperty("name", arena.name());
        json.addProperty("mode", arena.mode());
        json.addProperty("world", arena.world());
        json.addProperty("source", arena.source());
        json.addProperty("checked", arena.checked());
        json.addProperty("border", arena.borderRadius());
        json.addProperty("extractionRadius", arena.extractionRadius());
        json.add("center", pointJson(arena.center()));
        json.add("hostage", pointJson(arena.hostage()));
        json.add("extraction", pointJson(arena.extraction()));
        json.add("podium", pointJson(arena.podium()));
        json.add("alphaSpawns", pointsJson(arena.spawns(Team.ALPHA)));
        json.add("bravoSpawns", pointsJson(arena.spawns(Team.BRAVO)));
        JsonArray issues = new JsonArray();
        arena.setupIssues().forEach(issues::add);
        json.add("issues", issues);
        json.addProperty("playable", arena.isReady());
        return json;
    }

    private Response editArena(String rawId, JsonObject body) throws IOException {
        String id = rawId == null ? "" : rawId.trim().toLowerCase(Locale.ROOT);
        if (!ArenaIO.isId(id)) {
            throw new BadRequest("'" + rawId + "' is not a map id");
        }
        Path file = arenaFile(id);
        Arena arena = ArenaIO.loadEditable(file).orElse(null);
        if (arena == null) {
            arena = new Arena(id, MapCatalog.displayName(id), Arena.MODE_HOSTAGE_RESCUE);
        }
        if (body.has("name") && !body.get("name").getAsString().isBlank()) {
            arena = new Arena(id, body.get("name").getAsString().trim(), arena.mode());
        }
        if (body.has("center")) {
            arena.center(point(body.get("center"), "center"));
        }
        if (body.has("hostage")) {
            arena.hostage(point(body.get("hostage"), "hostage"));
        }
        if (body.has("extraction")) {
            arena.extraction(point(body.get("extraction"), "extraction"));
        }
        if (body.has("podium")) {
            arena.podium(point(body.get("podium"), "podium"));
        }
        if (body.has("alpha")) {
            arena.spawns(Team.ALPHA, points(body.get("alpha"), "alpha"));
        }
        if (body.has("bravo")) {
            arena.spawns(Team.BRAVO, points(body.get("bravo"), "bravo"));
        }
        if (body.has("addAlpha")) {
            for (ArenaPoint spawn : points(body.get("addAlpha"), "addAlpha")) {
                arena.addSpawn(Team.ALPHA, spawn);
            }
        }
        if (body.has("addBravo")) {
            for (ArenaPoint spawn : points(body.get("addBravo"), "addBravo")) {
                arena.addSpawn(Team.BRAVO, spawn);
            }
        }
        if (body.has("world")) {
            arena.world(body.get("world").getAsString());
        }
        if (body.has("source")) {
            arena.source(body.get("source").getAsString());
        }
        if (body.has("intro") && body.get("intro").isJsonArray()) {
            arena.introPoints(List.of());
            int index = 0;
            for (JsonElement pose : body.getAsJsonArray("intro")) {
                if (!pose.isJsonObject() || index > 31) {
                    continue;
                }
                JsonObject row = pose.getAsJsonObject();
                arena.setIntro(index++, new Arena.IntroPoint(
                        row.get("x").getAsDouble(),
                        row.get("y").getAsDouble(),
                        row.get("z").getAsDouble(),
                        row.has("yaw") ? row.get("yaw").getAsFloat() : 0.0F,
                        row.has("pitch") ? row.get("pitch").getAsFloat() : 0.0F));
            }
        }
        if (body.has("radius")) {
            arena.extractionRadius(body.get("radius").getAsDouble());
        }
        if (body.has("border")) {
            arena.borderRadius(body.get("border").getAsDouble());
        }
        if (body.has("checked")) {
            arena.checked(body.get("checked").getAsBoolean());
        }
        if (!ArenaIO.save(file, arena)) {
            return error(500, "Could not write " + pathText(file));
        }
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        json.addProperty("id", id);
        json.add("arena", arenaJson(arena));
        json.addProperty("message", arena.isReady()
                ? "Spawn points saved. " + MapCatalog.displayName(id) + " is playable."
                : "Saved. Still missing: " + String.join(", ", arena.setupIssues()));
        return Response.json(200, json);
    }

    private Response installMap(JsonObject body) {
        String archive = required(body, "archive");
        String runDirectory = body.has("runDirectory")
                ? body.get("runDirectory").getAsString().trim() : "";
        MapInstaller.Spawn fallback = null;
        if (body.has("x") && body.has("y") && body.has("z")) {
            fallback = new MapInstaller.Spawn(
                    body.get("x").getAsInt(), body.get("y").getAsInt(), body.get("z").getAsInt());
        }
        Path run = runDirectory.isBlank()
                ? this.serverDir
                : this.serverDir.resolve(runDirectory).normalize();
        MapInstaller.Result result = MapInstaller.install(this.configDir, run, archive, fallback);
        JsonObject json = new JsonObject();
        json.addProperty("ok", result.ok());
        json.addProperty("id", result.id());
        json.addProperty("message", result.message());
        return Response.json(result.ok() ? 200 : 400, json);
    }

    /** Arena files under this config, without touching the Fabric loader. */
    private List<String> arenaIds() throws IOException {
        List<String> ids = new ArrayList<>();
        Path directory = this.configDir.resolve(ArenaIO.FOLDER);
        if (!Files.isDirectory(directory)) {
            return ids;
        }
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString().toLowerCase(Locale.ROOT))
                    .filter(name -> name.endsWith(".json"))
                    .map(name -> name.substring(0, name.length() - ".json".length()))
                    .filter(ArenaIO::isId)
                    .sorted()
                    .forEach(ids::add);
        }
        return ids;
    }

    private Path arenaFile(String id) {
        return this.configDir.resolve(ArenaIO.FOLDER).resolve(id + ".json");
    }

    private Path readyMarker(String id) {
        return this.configDir.resolve("tacticalmc").resolve("ready")
                .resolve(id.replaceAll("[^A-Za-z0-9._-]", "_"));
    }

    // -------------------------------------------------------------------- logs

    private Response logsJson(Request request) throws IOException {
        int lines = DEFAULT_LOG_LINES;
        String raw = request.query().getOrDefault("lines", "");
        if (!raw.isBlank()) {
            try {
                lines = Math.max(20, Math.min(MAX_LOG_LINES, Integer.parseInt(raw)));
            } catch (NumberFormatException e) {
                throw new BadRequest("lines must be a number");
            }
        }
        Path log = newestLog();
        JsonObject json = new JsonObject();
        json.addProperty("file", log == null ? "" : pathText(log));
        JsonArray rows = new JsonArray();
        if (log != null) {
            List<String> all = Files.readAllLines(log, StandardCharsets.UTF_8);
            int from = Math.max(0, all.size() - lines);
            for (int index = from; index < all.size(); index++) {
                rows.add(all.get(index));
            }
        }
        json.add("lines", rows);
        return Response.json(200, json);
    }

    private Path newestLog() throws IOException {
        Path logs = this.serverDir.resolve("logs");
        Path folder = Files.isDirectory(logs) ? logs : this.serverDir;
        if (!Files.isDirectory(folder)) {
            return null;
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".log"))
                    .max(Comparator.comparingLong(path -> path.toFile().lastModified()))
                    .orElse(null);
        }
    }

    // ------------------------------------------------------------------- debug

    private Response debugJson() throws IOException {
        JsonObject json = debugObject();
        json.add("lobby", this.host.lobbyHealth());
        return Response.json(200, json);
    }

    private JsonObject debugObject() {
        JsonObject json = new JsonObject();
        Runtime runtime = Runtime.getRuntime();
        json.addProperty("javaVersion", System.getProperty("java.version", "?"));
        json.addProperty("javaVendor", System.getProperty("java.vendor", "?"));
        json.addProperty("os", System.getProperty("os.name", "?") + " "
                + System.getProperty("os.version", ""));
        json.addProperty("uptimeSeconds", java.lang.management.ManagementFactory
                .getRuntimeMXBean().getUptime() / 1000L);
        json.addProperty("threads", Thread.activeCount());
        json.addProperty("heapUsedMb", (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024));
        json.addProperty("heapMaxMb", runtime.maxMemory() / (1024 * 1024));
        json.addProperty("cpus", runtime.availableProcessors());
        json.addProperty("configDir", pathText(this.configDir));
        json.addProperty("serverDir", pathText(this.serverDir));
        json.addProperty("stateFile", pathText(this.state.file()));
        return json;
    }

    // ------------------------------------------------------------------ helper

    private Response require(String method, String expected, Action action) throws IOException {
        if (!expected.equals(method)) {
            return error(405, method + " is not allowed here; use " + expected);
        }
        return action.run();
    }

    private JsonObject body(Request request) {
        if (request.body() == null || request.body().isBlank()) {
            return new JsonObject();
        }
        if (request.body().length() > MAX_BODY) {
            throw new BadRequest("body is too large");
        }
        try {
            JsonElement parsed = JsonParser.parseString(request.body());
            if (!parsed.isJsonObject()) {
                throw new BadRequest("expected a JSON object");
            }
            return parsed.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new BadRequest("malformed JSON");
        }
    }

    private static JsonArray array(List<JsonObject> rows) {
        JsonArray json = new JsonArray();
        rows.forEach(json::add);
        return json;
    }

    private static JsonArray pointsJson(List<ArenaPoint> points) {
        JsonArray rows = new JsonArray();
        points.forEach(point -> rows.add(pointJson(point)));
        return rows;
    }

    private static JsonArray pointJson(ArenaPoint point) {
        JsonArray row = new JsonArray();
        if (point != null) {
            row.add(point.x());
            row.add(point.y());
            row.add(point.z());
        }
        return row;
    }

    private static ArenaPoint point(JsonElement element, String field) {
        int[] values = coordinates(element, field);
        return new ArenaPoint(values[0], values[1], values[2]);
    }

    private static List<ArenaPoint> points(JsonElement element, String field) {
        if (element == null || !element.isJsonArray()) {
            throw new BadRequest(field + " must be an array of [x, y, z] points");
        }
        List<ArenaPoint> points = new ArrayList<>();
        for (JsonElement row : element.getAsJsonArray()) {
            int[] values = coordinates(row, field);
            points.add(new ArenaPoint(values[0], values[1], values[2]));
        }
        return points;
    }

    private static int[] coordinates(JsonElement element, String field) {
        if (element == null || !element.isJsonArray() || element.getAsJsonArray().size() != 3) {
            throw new BadRequest(field + " must be [x, y, z]");
        }
        JsonArray row = element.getAsJsonArray();
        int[] values = new int[3];
        for (int index = 0; index < 3; index++) {
            try {
                values[index] = row.get(index).getAsInt();
            } catch (RuntimeException e) {
                throw new BadRequest(field + " must contain whole numbers");
            }
        }
        return values;
    }

    private static String required(JsonObject body, String key) {
        if (!body.has(key) || body.get(key).isJsonNull()
                || body.get(key).getAsString().trim().isEmpty()) {
            throw new BadRequest(key + " is required");
        }
        return body.get(key).getAsString().trim();
    }

    private static String string(JsonObject body, String key, String fallback) {
        return body.has(key) && !body.get(key).isJsonNull()
                ? body.get(key).getAsString().trim() : fallback;
    }

    private static int intValue(JsonElement element, String key) {
        try {
            return element.getAsInt();
        } catch (RuntimeException e) {
            throw new BadRequest(key + " must be a whole number");
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String pathText(Path path) {
        return path == null ? "" : path.toAbsolutePath().normalize().toString();
    }

    private Path propertiesFile() {
        return this.serverDir.resolve("server.properties");
    }

    private Path configFile() {
        return this.configDir.resolve("tacticalmc.json");
    }

    private static Response error(int status, String message) {
        JsonObject json = new JsonObject();
        json.addProperty("ok", false);
        json.addProperty("error", message == null ? "error" : message);
        return Response.json(status, json);
    }

    private interface Action {
        Response run() throws IOException;
    }

    /** A client mistake; answered with 400 and the message. */
    private static final class BadRequest extends RuntimeException {
        BadRequest(String message) {
            super(message);
        }
    }
}
