package com.tacticalmc.matchmaking;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Client-side mirror of the matchmaking coordinator. The socket client writes
 * every server frame through {@link #apply(String)}; screens read the state
 * from this cache instead of holding JSON.
 *
 * <p>Deliberately free of Minecraft classes so the parsing rules can be
 * exercised off the render thread (and in a headless test).
 */
public final class ClientMatchCache {
    /** Default countdown advertised by {@code MatchmakingCoordinatorServer}. */
    public static final int DEFAULT_COUNTDOWN_SECONDS = 3;
    private static final int MAX_COUNTDOWN_SECONDS = 10;

    /** Why a queued group is not starting: too few players, every map taken, or ready. */
    public enum QueueState {
        UNKNOWN,
        WAITING_FOR_PLAYERS,
        SERVER_BUSY,
        READY
    }

    /** Where this client is in the matchmaking flow. */
    public enum Phase {
        /** Nothing requested yet. */
        IDLE,
        /** Socket is opening or the join frame was just sent. */
        CONNECTING,
        /** Waiting in the queue. */
        QUEUED,
        /** A match was found and the 3-2-1 countdown is running. */
        MATCH_FOUND,
        /** Countdown finished and {@code ConnectScreen} took over. */
        CONNECTING_TO_MATCH,
        /** The game server has the ticket; the player is in the match. */
        IN_MATCH,
        /** The coordinator or the network dropped us. */
        DISCONNECTED,
        /** The coordinator rejected the request (queue full, bad payload...). */
        FAILED
    }

    /** One row of the {@code players} array in a {@code match_found} frame. */
    public record Player(String name, UUID id, String team) {
    }

    /**
     * A found match: everything needed to show the countdown and to join the
     * game server. The token is the coordinator's proof that this player was
     * matched and is kept here until the match server claims it.
     */
    public record MatchTicket(
            String matchId,
            String mapId,
            String team,
            String host,
            int port,
            String token,
            int countdownSeconds,
            List<Player> players) {
        public MatchTicket {
            players = List.copyOf(players);
        }

        /** {@code host:port} as the player would type it. */
        public String addressLabel() {
            return host + ":" + port;
        }

            }

    private Phase phase = Phase.IDLE;
    private UUID playerId;
    private int queueCount;
    private int queueNeeded;
    private int queuePosition = -1;
    private MatchTicket ticket;
    private QueueState queueState = QueueState.UNKNOWN;
    private boolean ticketSent;
    private long ticketSentAt;
    private boolean seatConfirmed;
    private int countdownSeconds;
    private long countdownStartedAt;
    private String message = "";
    private long updatedAt = System.currentTimeMillis();

    public synchronized void reset() {
        this.phase = Phase.IDLE;
        this.playerId = null;
        this.queueCount = 0;
        this.queueNeeded = 0;
        this.queuePosition = -1;
        this.ticket = null;
        this.queueState = QueueState.UNKNOWN;
        this.ticketSent = false;
        this.seatConfirmed = false;
        this.countdownSeconds = 0;
        this.countdownStartedAt = 0L;
        this.message = "";
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized Phase phase() {
        return this.phase;
    }

    public synchronized UUID playerId() {
        return this.playerId;
    }

    public synchronized int queueCount() {
        return this.queueCount;
    }

    public synchronized int queueNeeded() {
        return this.queueNeeded;
    }

    public synchronized int queuePosition() {
        return this.queuePosition;
    }

    public synchronized MatchTicket ticket() {
        return this.ticket;
    }

    public synchronized QueueState queueState() {
        return this.queueState;
    }

    /** The ticket this client still has to hand over, without consuming it. */
    public synchronized MatchTicket pendingTicket() {
        return this.ticket == null || this.ticketSent ? null : this.ticket;
    }

    /**
     * The ticket this client should hand to the arena now, or null when there
     * is none or it has already been sent. This is the only way a ticket leaves
     * the cache, and the sent flag is what stops a second send.
     */
    public synchronized MatchTicket nextTicketToSend() {
        if (this.ticket == null || this.ticketSent) {
            return null;
        }
        this.ticketSent = true;
        this.ticketSentAt = System.currentTimeMillis();
        this.seatConfirmed = false;
        return this.ticket;
    }

    /** The arena sent match state, so the seat is real; the watchdog stands down. */
    public synchronized void markSeatConfirmed() {
        this.seatConfirmed = true;
    }

    /** Whether the handoff ticket has already gone to an arena. */
    public synchronized boolean handoffSent() {
        return this.ticketSent;
    }

    /** True when a sent ticket was never acknowledged within {@code millis}. */
    public synchronized boolean seatTimedOut(long millis) {
        return this.ticketSent && !this.seatConfirmed
                && System.currentTimeMillis() - this.ticketSentAt >= millis;
    }

    /** Drops a handoff nobody accepted, so the player can queue again. */
    public synchronized void abandonHandoff() {
        this.phase = Phase.DISCONNECTED;
        this.ticket = null;
        this.ticketSent = false;
        this.seatConfirmed = false;
        this.updatedAt = System.currentTimeMillis();
    }

    public synchronized int countdownSeconds() {
        return this.countdownSeconds;
    }

    public synchronized String message() {
        return this.message;
    }

    public synchronized long updatedAt() {
        return this.updatedAt;
    }

            /** Call when the socket starts opening. */
    public synchronized void markConnecting() {
        this.phase = Phase.CONNECTING;
        this.message = "";
        this.updatedAt = System.currentTimeMillis();
    }

    /** Call when the countdown hands over to {@code ConnectScreen}. */
    public synchronized void markConnectingToMatch() {
        if (this.phase == Phase.MATCH_FOUND) {
            this.phase = Phase.CONNECTING_TO_MATCH;
        }
        this.ticketSent = false;
        this.seatConfirmed = false;
        this.updatedAt = System.currentTimeMillis();
    }

    /** Call once the game server has been handed the ticket. */
    public synchronized void markInMatch() {
        this.phase = Phase.IN_MATCH;
        this.seatConfirmed = true;
        this.updatedAt = System.currentTimeMillis();
    }

    /** Call when the socket dies; any pending ticket is no longer trustworthy. */
    public synchronized void markDisconnected(String reason) {
        this.phase = Phase.DISCONNECTED;
        this.message = reason == null ? "connection lost" : reason;
        this.ticket = null;
        this.ticketSent = false;
        this.seatConfirmed = false;
        this.queueCount = 0;
        this.queuePosition = -1;
        this.updatedAt = System.currentTimeMillis();
    }

    /**
     * The game server connection dropped. Leaving the lobby for the arena is a
     * disconnect too, so during the handoff the ticket must survive; every other
     * disconnect is final and clears it. The rule lives here, with the ticket,
     * so nothing else has to special-case the phase.
     */
    public synchronized void onServerDisconnected(String reason) {
        // A dealt match can lose its queue socket one tick before the countdown
        // marks CONNECTING_TO_MATCH. Dropping the ticket in that window left the
        // second player standing unseated in the arena. Both phases own it.
        if ((this.phase == Phase.MATCH_FOUND || this.phase == Phase.CONNECTING_TO_MATCH)
                && this.ticket != null) {
            this.updatedAt = System.currentTimeMillis();
            return;
        }
        if (this.phase == Phase.IN_MATCH) {
            // Leaving the arena ends this client's match: a finished match, a
            // quit or a kick all mean the same thing to the lobby.
            reset();
            return;
        }
        markDisconnected(reason);
    }

    /**
     * Applies one coordinator frame.
     *
     * @return true only when the frame carried a new {@code match_found}
     *         ticket, so the caller knows to start the countdown exactly once.
     */
    public synchronized boolean apply(String json) {
        if (json == null || json.isBlank()) {
            return false;
        }
        JsonObject frame;
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
                return false;
            }
            frame = parsed.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            return false;
        }
        String type = string(frame, "type");
        if (type == null) {
            return false;
        }
        this.updatedAt = System.currentTimeMillis();
        switch (type) {
            case "queued" -> {
                // Once a match has been dealt, this client is already connecting
                // to its arena. A queue broadcast that crossed the match_found
                // frame in flight must not clear the ticket: doing so left the
                // second player standing in the arena unseated, and the server
                // then cancelled a round that looked fully occupied in the HUD.
                if (this.phase == Phase.MATCH_FOUND || this.phase == Phase.CONNECTING_TO_MATCH
                        || this.phase == Phase.IN_MATCH) {
                    return false;
                }
                UUID id = uuid(frame, "playerId");
                if (id != null) {
                    this.playerId = id;
                }
                this.phase = Phase.QUEUED;
                this.ticket = null;
                this.queueCount = intValue(frame, "count", 0);
                this.queueNeeded = intValue(frame, "needed", 0);
                this.queuePosition = intValue(frame, "position", -1);
                this.queueState = parseQueueState(string(frame, "state"));
                this.message = "";
                return false;
            }
            case "match_found" -> {
                MatchTicket found = parseTicket(frame);
                if (found == null) {
                    return false;
                }
                this.ticket = found;
                this.ticketSent = false;
                this.seatConfirmed = false;
                this.phase = Phase.MATCH_FOUND;
                this.countdownSeconds = found.countdownSeconds();
                this.countdownStartedAt = this.updatedAt;
                this.queueCount = 0;
                this.queuePosition = -1;
                this.queueNeeded = 0;
                this.message = "";
                return true;
            }
            case "left" -> {
                this.phase = Phase.IDLE;
                this.ticket = null;
                this.queueState = QueueState.UNKNOWN;
                this.ticketSent = false;
                this.seatConfirmed = false;
                this.queueCount = 0;
                this.queuePosition = -1;
                this.message = "";
                return false;
            }
            case "pong" -> {
                return false;
            }
            case "error" -> {
                String reason = string(frame, "message");
                this.phase = Phase.FAILED;
                this.message = reason == null || reason.isBlank() ? "matchmaking error" : reason;
                this.ticket = null;
                this.queueCount = 0;
                this.queuePosition = -1;
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    /** Milliseconds left on the 3-2-1 countdown; 0 once it has elapsed. */
    public synchronized long remainingCountdownMillis() {
        if (this.phase != Phase.MATCH_FOUND || this.countdownSeconds <= 0) {
            return 0L;
        }
        long endsAt = this.countdownStartedAt + this.countdownSeconds * 1000L;
        return Math.max(0L, endsAt - System.currentTimeMillis());
    }

    /** Whole seconds still shown, rounded up so 2.1s left reads as 3. */
    public synchronized int remainingCountdownSeconds() {
        long remaining = remainingCountdownMillis();
        if (remaining <= 0L) {
            return 0;
        }
        return (int) ((remaining + 999L) / 1000L);
    }

    /** Countdown completion in 0..1, for the progress bar. */
    public synchronized double countdownProgress() {
        if (this.countdownSeconds <= 0) {
            return 1.0;
        }
        long total = this.countdownSeconds * 1000L;
        long elapsed = System.currentTimeMillis() - this.countdownStartedAt;
        return Math.max(0.0, Math.min(1.0, (double) elapsed / (double) total));
    }

    private static MatchTicket parseTicket(JsonObject frame) {
        String matchId = string(frame, "matchId");
        String mapId = string(frame, "mapId");
        String host = string(frame, "host");
        String token = string(frame, "token");
        int port = intValue(frame, "port", -1);
        if (matchId == null || mapId == null || host == null || token == null) {
            return null;
        }
        if (port < 1 || port > 65535) {
            return null;
        }
        String team = string(frame, "team");
        int countdown = intValue(frame, "countdown", DEFAULT_COUNTDOWN_SECONDS);
        countdown = Math.max(1, Math.min(MAX_COUNTDOWN_SECONDS, countdown));

        List<Player> players = new ArrayList<>();
        JsonElement rawPlayers = frame.get("players");
        if (rawPlayers != null && rawPlayers.isJsonArray()) {
            JsonArray array = rawPlayers.getAsJsonArray();
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject row = element.getAsJsonObject();
                String name = string(row, "name");
                UUID id = uuid(row, "uuid");
                if (name == null || id == null) {
                    continue;
                }
                players.add(new Player(name, id, string(row, "team")));
            }
        }
        return new MatchTicket(matchId, mapId, team == null ? "SPECTATOR" : team,
                host, port, token, countdown, players);
    }

    private static QueueState parseQueueState(String raw) {
        if (raw == null) {
            return QueueState.UNKNOWN;
        }
        try {
            return QueueState.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return QueueState.UNKNOWN;
        }
    }

    private static String string(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return null;
        }
        String value = element.getAsString();
        return value == null || value.isBlank() ? null : value;
    }

    private static int intValue(JsonObject object, String key, int fallback) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return element.getAsInt();
        } catch (NumberFormatException | UnsupportedOperationException e) {
            return fallback;
        }
    }

    private static UUID uuid(JsonObject object, String key) {
        String value = string(object, key);
        if (value == null || value.length() != 36) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
