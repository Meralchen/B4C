package com.tacticalmc.admin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * What the admin console keeps between restarts: who is banned and which rounds
 * have been played. Both live in {@code config/tacticalmc/admin-state.json}, so
 * a server restart does not wipe the operator's ban list or the round history.
 *
 * <p>Plain filesystem code with no Minecraft types, so the ban rule and the
 * history can be exercised in a unit test. Writes go through a temporary file
 * and an atomic move; a crash mid-save leaves the previous state intact.
 */
public final class AdminState {
    /** Newest rounds kept; older entries are dropped so the file cannot grow forever. */
    public static final int MAX_ROUNDS = 200;
    public static final int MAX_BANS = 500;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "admin-state.json";

    private static AdminState shared;

    private final Path file;
    private final List<Round> rounds = new ArrayList<>();
    private final List<Ban> bans = new ArrayList<>();

    /** One player of a recorded round. */
    public static final class RoundPlayer {
        public String name = "";
        public String uuid = "";
        public String team = "SPECTATOR";
    }

    /** One dealt round and how it ended. {@code endedAt} is 0 while it runs. */
    public static final class Round {
        public String matchId = "";
        public String mapId = "";
        public List<RoundPlayer> players = new ArrayList<>();
        public long startedAt;
        public long endedAt;
        public String status = "RUNNING";
    }

    /** One banned player: name or uuid, the key the lobby checks on join. */
    public static final class Ban {
        public String id = "";
        public String player = "";
        public String reason = "";
        public long createdAt;
    }

    private AdminState(Path file) {
        this.file = file;
        load();
    }

    /** The state file beside the running server's config. */
    public static synchronized AdminState shared() {
        if (shared == null) {
            shared = new AdminState(FabricLoader.getInstance().getConfigDir()
                    .resolve("tacticalmc").resolve(FILE_NAME));
        }
        return shared;
    }

    /** A state in an explicit file, for tests and tools. */
    public static AdminState at(Path file) {
        return new AdminState(file);
    }

    public Path file() {
        return this.file;
    }

    // ------------------------------------------------------------------ rounds

    /** Records a freshly dealt round as running. */
    public synchronized Round startRound(String matchId, String mapId, List<RoundPlayer> players) {
        Round round = findRound(matchId);
        if (round == null) {
            round = new Round();
            round.matchId = matchId == null ? "" : matchId;
            round.startedAt = System.currentTimeMillis();
            round.status = "RUNNING";
            this.rounds.add(0, round);
            trimRounds();
        }
        round.mapId = mapId == null ? "" : mapId;
        round.players = players == null ? new ArrayList<>() : new ArrayList<>(players);
        round.endedAt = 0L;
        round.status = "RUNNING";
        save();
        return round;
    }

    /** Marks a round finished; a no-op when the id was never recorded. */
    public synchronized boolean endRound(String matchId) {
        Round round = findRound(matchId);
        if (round == null) {
            return false;
        }
        if (round.endedAt == 0L) {
            round.endedAt = System.currentTimeMillis();
            round.status = "FINISHED";
            save();
        }
        return true;
    }

    /**
     * Closes rounds whose match is no longer held by any game server. A match
     * that never reported {@code /arena/free} (a crashed map) would otherwise
     * show as running forever.
     */
    public synchronized int closeOrphans(Collection<String> liveMatchIds) {
        int closed = 0;
        long now = System.currentTimeMillis();
        for (Round round : this.rounds) {
            if (round.endedAt != 0L) {
                continue;
            }
            if (liveMatchIds != null && liveMatchIds.contains(round.matchId)) {
                continue;
            }
            round.endedAt = now;
            round.status = "CLOSED";
            closed++;
        }
        if (closed > 0) {
            save();
        }
        return closed;
    }

    public synchronized List<Round> rounds() {
        List<Round> copy = new ArrayList<>(this.rounds.size());
        for (Round round : this.rounds) {
            copy.add(copyOf(round));
        }
        return copy;
    }

    // -------------------------------------------------------------------- bans

    /** Bans a player by name or uuid; bans the same key twice instead of duplicating. */
    public synchronized Ban ban(String player, String reason) {
        String key = key(player);
        if (key.isEmpty()) {
            return null;
        }
        for (Ban existing : this.bans) {
            if (existing.id.equalsIgnoreCase(key)) {
                existing.reason = reason == null ? "" : reason.trim();
                save();
                return existing;
            }
        }
        Ban ban = new Ban();
        ban.id = key;
        ban.player = player.trim();
        ban.reason = reason == null ? "" : reason.trim();
        ban.createdAt = System.currentTimeMillis();
        this.bans.add(0, ban);
        while (this.bans.size() > MAX_BANS) {
            this.bans.remove(this.bans.size() - 1);
        }
        save();
        return ban;
    }

    /** Removes every ban that matches the name or uuid, case-insensitively. */
    public synchronized int unban(String player) {
        String key = key(player);
        int before = this.bans.size();
        this.bans.removeIf(ban -> ban.id.equalsIgnoreCase(key));
        if (this.bans.size() != before) {
            save();
        }
        return before - this.bans.size();
    }

    public synchronized List<Ban> bans() {
        List<Ban> copy = new ArrayList<>(this.bans.size());
        for (Ban ban : this.bans) {
            Ban row = new Ban();
            row.id = ban.id;
            row.player = ban.player;
            row.reason = ban.reason;
            row.createdAt = ban.createdAt;
            copy.add(row);
        }
        return copy;
    }

    /** True when this player's uuid or name is on the list. */
    public synchronized boolean isBanned(UUID id, String name) {
        if (this.bans.isEmpty()) {
            return false;
        }
        String uuid = id == null ? "" : id.toString();
        String lowerName = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        for (Ban ban : this.bans) {
            if (!uuid.isEmpty() && ban.id.equalsIgnoreCase(uuid)) {
                return true;
            }
            if (!lowerName.isEmpty() && ban.id.equalsIgnoreCase(lowerName)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------- persistence

    private void load() {
        if (this.file == null || Files.notExists(this.file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            Data data = GSON.fromJson(reader, Data.class);
            if (data == null) {
                return;
            }
            if (data.rounds != null) {
                this.rounds.addAll(data.rounds);
            }
            if (data.bans != null) {
                this.bans.addAll(data.bans);
            }
        } catch (IOException | JsonSyntaxException e) {
            // A corrupt file must not stop the lobby; it starts empty and the
            // next save replaces it.
            this.rounds.clear();
            this.bans.clear();
        }
    }

    private void save() {
        if (this.file == null) {
            return;
        }
        Data data = new Data();
        data.rounds = new ArrayList<>(this.rounds);
        data.bans = new ArrayList<>(this.bans);
        try {
            Path parent = this.file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = this.file.resolveSibling(this.file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailure) {
                Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            // Best effort: the action the operator asked for already happened.
        }
    }

    private Round findRound(String matchId) {
        if (matchId == null) {
            return null;
        }
        for (Round round : this.rounds) {
            if (round.matchId.equals(matchId)) {
                return round;
            }
        }
        return null;
    }

    private void trimRounds() {
        while (this.rounds.size() > MAX_ROUNDS) {
            this.rounds.remove(this.rounds.size() - 1);
        }
    }

    private static Round copyOf(Round round) {
        Round copy = new Round();
        copy.matchId = round.matchId;
        copy.mapId = round.mapId;
        copy.startedAt = round.startedAt;
        copy.endedAt = round.endedAt;
        copy.status = round.status;
        for (RoundPlayer player : round.players) {
            RoundPlayer row = new RoundPlayer();
            row.name = player.name;
            row.uuid = player.uuid;
            row.team = player.team;
            copy.players.add(row);
        }
        return copy;
    }

    private static String key(String player) {
        return player == null ? "" : player.trim().toLowerCase(Locale.ROOT);
    }

    private static final class Data {
        List<Round> rounds;
        List<Ban> bans;
    }
}
