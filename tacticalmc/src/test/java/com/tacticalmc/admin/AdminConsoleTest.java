package com.tacticalmc.admin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The operator console: bans, round history, file edits and the JSON API. */
class AdminConsoleTest {

    @TempDir
    Path dir;

    @Test
    void bansMatchNameOrUuidAndSurviveAReload() {
        Path file = dir.resolve("admin-state.json");
        AdminState state = AdminState.at(file);
        state.ban("Alice", "griefing");

        assertTrue(state.isBanned(UUID.randomUUID(), "alice"));
        assertTrue(state.isBanned(UUID.randomUUID(), "ALICE"));
        assertFalse(state.isBanned(UUID.randomUUID(), "Bob"));

        AdminState reloaded = AdminState.at(file);
        assertTrue(reloaded.isBanned(UUID.randomUUID(), "Alice"));
        assertEquals(1, reloaded.bans().size());
        assertEquals("griefing", reloaded.bans().get(0).reason);

        assertEquals(1, reloaded.unban("alice"));
        assertFalse(AdminState.at(file).isBanned(UUID.randomUUID(), "Alice"));
    }

    @Test
    void aUuidBanCatchesTheSamePlayerUnderANewName() {
        UUID id = UUID.randomUUID();
        AdminState state = AdminState.at(dir.resolve("admin-state.json"));
        state.ban(id.toString(), "cheating");

        assertTrue(state.isBanned(id, "Renamed"));
        assertFalse(state.isBanned(UUID.randomUUID(), "Renamed"));
    }

    @Test
    void roundHistoryRecordsPlayersAndClosesOnEndOrOrphanSweep() {
        Path file = dir.resolve("admin-state.json");
        AdminState state = AdminState.at(file);
        AdminState.RoundPlayer player = new AdminState.RoundPlayer();
        player.name = "Alice";
        player.uuid = UUID.randomUUID().toString();
        player.team = "ATTACKERS";

        state.startRound("match-1", "chalet", List.of(player));
        state.startRound("match-2", "house", List.of(player));
        assertEquals("RUNNING", state.rounds().get(0).status);

        assertTrue(state.endRound("match-1"));
        AdminState.Round ended = AdminState.at(file).rounds().stream()
                .filter(round -> round.matchId.equals("match-1")).findFirst().orElseThrow();
        assertEquals("FINISHED", ended.status);
        assertTrue(ended.endedAt >= ended.startedAt);
        assertEquals(1, ended.players.size());
        assertEquals("ATTACKERS", ended.players.get(0).team);

        // match-2 never reported free: the sweep closes it as an orphan.
        assertEquals(1, state.closeOrphans(List.of()));
        assertEquals("CLOSED", AdminState.at(file).rounds().stream()
                .filter(round -> round.matchId.equals("match-2")).findFirst().orElseThrow().status);
    }

    @Test
    void propertiesEditorKeepsCommentsAndRejectsBadValues() throws IOException {
        Path file = dir.resolve("server.properties");
        Files.writeString(file, String.join("\n",
                "# B4C server",
                "motd=old",
                "max-players=12",
                "level-name=chalet",
                ""), StandardCharsets.UTF_8);

        Map<String, String> saved = ServerProperties.apply(file, Map.of(
                "motd", "B4C lobby", "max-players", "24"));
        assertEquals("B4C lobby", saved.get("motd"));
        assertEquals("24", saved.get("max-players"));
        // Not on the whitelist, untouched.
        assertEquals("chalet", saved.get("level-name"));

        String text = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(text.contains("# B4C server"), "comment survived: " + text);
        assertTrue(text.contains("level-name=chalet"));

        assertTrue(throwsBadRequest(() -> ServerProperties.apply(file, Map.of("level-name", "house"))));
        assertTrue(throwsBadRequest(() -> ServerProperties.apply(file, Map.of("max-players", "999"))));
        assertTrue(throwsBadRequest(() -> ServerProperties.apply(file, Map.of("difficulty", "nightmare"))));
        assertTrue(throwsBadRequest(() -> ServerProperties.apply(file, Map.of("online-mode", "yes"))));
    }

    @Test
    void motdCannotInjectASecondProperty() throws IOException {
        Path file = dir.resolve("server.properties");
        ServerProperties.apply(file, Map.of("motd", "hello\nmax-players=1"));
        String text = Files.readString(file, StandardCharsets.UTF_8);
        // The newline was folded into the motd, never written as its own line.
        assertEquals(1, text.lines().filter(line -> line.startsWith("motd=")).count());
        assertTrue(text.contains("motd=hello max-players=1"), text);
        assertEquals(0, text.lines().filter(line -> line.equals("max-players=1")).count());
    }

    @Test
    void stateListsQueueMatchesRoundsBansAndMaps() throws IOException {
        FakeHost host = new FakeHost(dir);
        AdminApi api = new AdminApi(host, host.state, dir, dir);
        host.queue.add(player("Alice", "chalet"));
        host.matches.add(match("m-1", "house"));
        host.state.startRound("m-1", "house", List.of(roundPlayer("Alice")));

        AdminApi.Response response = api.handle(get("/admin/api/state"));
        assertEquals(200, response.status());
        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        assertEquals(1, json.getAsJsonArray("queue").size());
        assertEquals(1, json.getAsJsonArray("matches").size());
        assertEquals(1, json.getAsJsonArray("rounds").size());
        assertEquals("house", json.getAsJsonArray("matches").get(0).getAsJsonObject()
                .get("mapId").getAsString());
        assertTrue(json.has("maps"));
        assertTrue(json.getAsJsonArray("maps").size() >= 5);
        assertTrue(json.has("archives"));
    }

    @Test
    void apiBansKicksStartsAndEndsRounds() {
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);

        AdminApi.Response banned = api.handle(post("/admin/api/bans",
                "{\"player\":\"Alice\",\"reason\":\"griefing\"}"));
        assertEquals(200, banned.status());
        assertTrue(host.state.isBanned(UUID.randomUUID(), "Alice"));

        assertEquals(200, api.handle(post("/admin/api/queue/kick", "{\"player\":\"Alice\"}")).status());
        assertEquals("Alice", host.lastKick);

        assertEquals(200, api.handle(post("/admin/api/queue/clear", "{}")).status());
        assertEquals(1, host.clearCalls);

        AdminApi.Response started = api.handle(post("/admin/api/rounds/start", "{\"map\":\"house\"}"));
        assertEquals(200, started.status());
        assertEquals("house", host.lastStartMap);
        assertEquals("fake-match", JsonParser.parseString(started.body()).getAsJsonObject()
                .get("matchId").getAsString());

        assertEquals(200, api.handle(post("/admin/api/rounds/end", "{\"matchId\":\"fake-match\"}")).status());
        assertEquals("fake-match", host.lastEnded);

        AdminApi.Response unban = api.handle(new AdminApi.Request("DELETE", "/admin/api/bans",
                Map.of("player", "alice"), ""));
        assertEquals(200, unban.status());
        assertFalse(host.state.isBanned(UUID.randomUUID(), "Alice"));
    }

    @Test
    void apiReportsAQueueThatCannotStart() {
        FakeHost host = new FakeHost();
        host.startResult = null;
        AdminApi api = new AdminApi(host, host.state, dir, dir);
        assertEquals(409, api.handle(post("/admin/api/rounds/start", "{}")).status());
    }

    @Test
    void arenaEditorWritesSpawnPointsAndMakesTheMapPlayable() throws IOException {
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);

        AdminApi.Response response = api.handle(post("/admin/api/maps/chalet/arena",
                "{\"alpha\":[[10,70,10],[12,70,10],[14,70,10]],"
                        + "\"bravo\":[[-10,70,-10],[-12,70,-10],[-14,70,-10]],"
                        + "\"hostage\":[-6,70,-6],\"extraction\":[6,70,6],"
                        + "\"center\":[0,70,0],\"border\":96,\"checked\":true,"
                        + "\"world\":\"chalet\",\"source\":\"authored\","
                        + "\"intro\":[{\"x\":5,\"y\":80,\"z\":5,\"yaw\":45,\"pitch\":20},"
                        + "{\"x\":-5,\"y\":80,\"z\":-5,\"yaw\":225,\"pitch\":20}]}"));
        assertEquals(200, response.status(), response.body());

        JsonObject arena = JsonParser.parseString(response.body()).getAsJsonObject()
                .getAsJsonObject("arena");
        assertEquals(3, arena.getAsJsonArray("alphaSpawns").size());
        assertEquals(3, arena.getAsJsonArray("bravoSpawns").size());
        assertEquals(96.0, arena.get("border").getAsDouble(), 0.001);
        assertTrue(Files.isRegularFile(dir.resolve("tacticalmc/arenas/chalet.json")));

        AdminApi.Response maps = api.handle(get("/admin/api/maps"));
        JsonArray rows = JsonParser.parseString(maps.body()).getAsJsonObject().getAsJsonArray("maps");
        JsonObject chalet = null;
        for (var row : rows) {
            if (row.getAsJsonObject().get("id").getAsString().equals("chalet")) {
                chalet = row.getAsJsonObject();
            }
        }
        assertNotNull(chalet);
        assertTrue(chalet.get("present").getAsBoolean());
        assertTrue(chalet.get("playable").getAsBoolean(), chalet.toString());
        assertTrue(chalet.get("issues").getAsJsonArray().isEmpty());
    }

    @Test
    void arenaEditorRejectsAMalformedPoint() {
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);
        assertEquals(400, api.handle(post("/admin/api/maps/chalet/arena",
                "{\"hostage\":[1,2]}")).status());
        assertEquals(400, api.handle(post("/admin/api/maps/Not A Map/arena", "{}")).status());
    }

    @Test
    void serverViewNeverLeaksTheTicketSecret() throws IOException {
        Files.createDirectories(dir.resolve("tacticalmc"));
        Files.writeString(dir.resolve("tacticalmc.json"),
                "{\"minPlayersToStart\":2,\"matchmakingSecret\":\"super-secret\"}",
                StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("server.properties"), "motd=hello\n", StandardCharsets.UTF_8);
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);

        String body = api.handle(get("/admin/api/server")).body();
        assertFalse(body.contains("super-secret"), "secret must not be returned");
        assertTrue(body.contains("(set)"));
        JsonObject json = JsonParser.parseString(body).getAsJsonObject();
        assertEquals("hello", json.getAsJsonObject("properties").get("motd").getAsString());
    }

    @Test
    void configEditorClampsAndRejectsUnknownKeys() throws IOException {
        Files.createDirectories(dir.resolve("tacticalmc"));
        Files.writeString(dir.resolve("tacticalmc.json"), "{\"minPlayersToStart\":6}",
                StandardCharsets.UTF_8);
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);

        assertEquals(200, api.handle(post("/admin/api/server/config",
                "{\"minPlayersToStart\":0,\"queueTimeoutSeconds\":9999}")).status());
        JsonObject config = JsonParser.parseString(Files.readString(dir.resolve("tacticalmc.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(1, config.get("minPlayersToStart").getAsInt());
        assertEquals(600, config.get("queueTimeoutSeconds").getAsInt());

        assertEquals(400, api.handle(post("/admin/api/server/config",
                "{\"matchmakingSecret\":\"hijack\"}")).status());
        assertEquals(400, api.handle(post("/admin/api/server/config",
                "{\"unknownKey\":1}")).status());
    }

    @Test
    void logsReturnTheNewestFileTail() throws IOException {
        Files.createDirectories(dir.resolve("logs"));
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            lines.add("line " + i);
        }
        Files.writeString(dir.resolve("logs/start-chalet.log"), String.join("\n", lines),
                StandardCharsets.UTF_8);
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);

        JsonObject logs = JsonParser.parseString(api.handle(
                new AdminApi.Request("GET", "/admin/api/logs", Map.of("lines", "20"), "")).body())
                .getAsJsonObject();
        assertEquals(20, logs.getAsJsonArray("lines").size());
        assertTrue(logs.get("file").getAsString().endsWith("start-chalet.log"));
    }

    @Test
    void methodAndPathMistakesAreAnsweredWithJson() {
        FakeHost host = new FakeHost();
        AdminApi api = new AdminApi(host, host.state, dir, dir);
        assertEquals(405, api.handle(get("/admin/api/rounds/start")).status());
        assertEquals(404, api.handle(get("/admin/api/nope")).status());
        assertEquals(404, api.handle(get("/not-admin")).status());
        AdminApi.Response malformed = api.handle(post("/admin/api/bans", "{not json"));
        assertEquals(400, malformed.status());
        assertTrue(malformed.body().contains("malformed JSON"));
    }

    // ---------------------------------------------------------------- fixtures

    private static AdminApi.Request get(String path) {
        return new AdminApi.Request("GET", path, Map.of(), "");
    }

    private static AdminApi.Request post(String path, String body) {
        return new AdminApi.Request("POST", path, Map.of(), body);
    }

    private static JsonObject player(String name, String map) {
        JsonObject row = new JsonObject();
        row.addProperty("player", name);
        row.addProperty("uuid", UUID.randomUUID().toString());
        row.addProperty("map", map);
        row.addProperty("seconds", 5);
        return row;
    }

    private static JsonObject match(String id, String map) {
        JsonObject row = new JsonObject();
        row.addProperty("matchId", id);
        row.addProperty("mapId", map);
        row.addProperty("mapName", map.toUpperCase(java.util.Locale.ROOT));
        row.addProperty("port", 25565);
        row.add("players", new JsonArray());
        return row;
    }

    private static AdminState.RoundPlayer roundPlayer(String name) {
        AdminState.RoundPlayer player = new AdminState.RoundPlayer();
        player.name = name;
        player.uuid = UUID.randomUUID().toString();
        player.team = "ALPHA";
        return player;
    }

    private static boolean throwsBadRequest(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException | java.io.UncheckedIOException e) {
            return true;
        }
    }

    /** A lobby double: records what the API asked it to do. */
    private static final class FakeHost implements AdminApi.Host {
        final AdminState state;

        FakeHost() {
            this(Path.of(System.getProperty("java.io.tmpdir")));
        }

        FakeHost(Path dir) {
            this.state = AdminState.at(dir.resolve("admin-state-" + UUID.randomUUID() + ".json"));
        }
        final List<JsonObject> queue = new ArrayList<>();
        final List<JsonObject> matches = new ArrayList<>();
        String lastStartMap;
        String lastKick;
        String lastEnded;
        int clearCalls;
        String startResult = "fake-match";

        @Override
        public JsonObject lobbyHealth() {
            JsonObject json = new JsonObject();
            json.addProperty("status", "ok");
            json.addProperty("queued", this.queue.size());
            json.addProperty("minPlayers", 2);
            json.addProperty("maxPlayers", 12);
            json.addProperty("startsIn", -1);
            json.addProperty("queueTimeoutSeconds", 30);
            json.addProperty("host", "127.0.0.1");
            json.addProperty("port", 25566);
            json.add("maps", new JsonArray());
            return json;
        }

        @Override
        public List<JsonObject> queuedPlayers() {
            return this.queue;
        }

        @Override
        public List<JsonObject> liveMatches() {
            return this.matches;
        }

        @Override
        public String startRound(String mapId) {
            this.lastStartMap = mapId;
            return this.startResult;
        }

        @Override
        public boolean endRound(String matchId) {
            this.lastEnded = matchId;
            return true;
        }

        @Override
        public boolean kick(String player) {
            this.lastKick = player;
            return true;
        }

        @Override
        public int clearQueue() {
            this.clearCalls++;
            return 1;
        }
    }
}
