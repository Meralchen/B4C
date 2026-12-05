package com.tacticalmc.matchmaking;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.tacticalmc.match.Team;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.tacticalmc.admin.AdminApi;
import com.tacticalmc.admin.AdminPage;
import com.tacticalmc.admin.AdminState;
import com.tacticalmc.arena.ArenaRegistry;
import com.tacticalmc.arena.MapCatalog;
import com.tacticalmc.config.ModConfigs;
import net.fabricmc.loader.api.FabricLoader;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.codec.http.QueryStringDecoder;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Pre-join matchmaking coordinator. Runs beside the Minecraft server on the
 * configured port (25566 by default) and talks JSON over plain HTTP and over a
 * WebSocket at {@code /queue}.
 *
 * <p>Flow: a launcher client joins the queue, the server answers with the live
 * {@code queued} count, and as soon as {@code minPlayersToStart} players are
 * waiting (1 or 2 for development, 12 for a real match) every waiting client
 * receives {@code match_found} with a three-second countdown, the rotated map,
 * its team, the match server host/port and a fresh join token. Matched players
 * are removed from the queue so the next group can form its own match.
 *
 * <p>HTTP clients that cannot hold a socket open use {@code POST /queue/join}
 * and then poll {@code GET /queue/status?uuid=...}; WebSocket clients get the
 * same payloads pushed as text frames.
 */
public final class MatchmakingCoordinatorServer implements AutoCloseable {
    public static final int DEFAULT_PORT = 25566;
    public static final int MAX_PLAYERS = 12;
    public static final int COUNTDOWN_SECONDS = 3;

    private static final long TICKET_TTL_MILLIS = 60_000L;
    private static final int MAX_NAME_LENGTH = 32;
    private static final int MAX_HTTP_BODY = 16 * 1024;

    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-matchmaking");
    private static final AttributeKey<UUID> PLAYER_ID = AttributeKey.valueOf("tacticalmc.matchmaking.player");

    private final Settings settings;
    /** The HMAC key every ticket is signed with; shared with the game servers. */
    private final String ticketSecret;
    private final Gson gson = new Gson();
    private final Object lock = new Object();
    private final Map<UUID, QueuedPlayer> queue = new LinkedHashMap<>();
    private final Map<UUID, MatchTicket> tickets = new LinkedHashMap<>();
    /**
     * Game ports that reported a live match, and its id. A server can hold one
     * match at a time: forming a second one on the same port sent the arriving
     * player into a world that was already playing, with no seat and no HUD.
     */
    private final ArenaReservations reservations = new ArenaReservations();
    /** Seats already taken by a game server, so a token cannot start a second match. */
    private final Set<UUID> claimed = new java.util.HashSet<>();
    /** Maps not handed out yet; refilled from a fresh shuffle once empty. */
    private final Deque<String> mapBag = new ArrayDeque<>();
    private String lastMapId;
    /** Bans and round history the operator console keeps between restarts. */
    private final AdminState adminState;
    /** Local operator API served at {@code /admin/api}. */
    private final AdminApi adminApi;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;
    private ScheduledFuture<?> queueSweep;
    private int boundPort;
    private volatile boolean running;

    public MatchmakingCoordinatorServer(Settings settings) {
        this.settings = settings;
        String secret = settings.ticketSecret();
        if (secret.isBlank()) {
            secret = TicketSigner.randomSecret();
        }
        if (!secret.equals(ModConfigs.get().matchmakingSecret)) {
            // The config file is the one key store: the game server that receives
            // the ticket reads it too, and a lone server hosts both roles. An
            // in-memory secret made every handed-off ticket look expired.
            ModConfigs.get().matchmakingSecret = secret;
            ModConfigs.save();
            LOGGER.info("Saved the matchmaking secret to config/tacticalmc.json so this "
                    + "server's game ports accept its tickets; copy the value to any other "
                    + "server that hosts a map for this lobby.");
        }
        this.ticketSecret = secret;
        Path configDir = FabricLoader.getInstance().getConfigDir();
        this.adminState = AdminState.at(configDir.resolve("tacticalmc").resolve("admin-state.json"));
        this.adminApi = new AdminApi(new AdminHost(), this.adminState, configDir,
                FabricLoader.getInstance().getGameDir());
    }

    /** Coordinator settings, normally derived from {@code ModConfigs}. */
    public record Settings(int port, int minPlayers, String advertisedHost, int gamePort,
                           Map<String, Integer> gamePorts, int queueTimeoutSeconds,
                           List<String> playableMaps, String ticketSecret) {
        public Settings {
            if (port < 0 || port > 65535) {
                throw new IllegalArgumentException("Matchmaking port out of range: " + port);
            }
            minPlayers = Math.max(1, Math.min(MAX_PLAYERS, minPlayers));
            advertisedHost = advertisedHost == null || advertisedHost.isBlank()
                    ? "127.0.0.1"
                    : advertisedHost.trim();
            if (gamePort < 1 || gamePort > 65535) {
                throw new IllegalArgumentException("Game port out of range: " + gamePort);
            }
            queueTimeoutSeconds = Math.max(ModConfigs.Config.MIN_QUEUE_TIMEOUT,
                    Math.min(ModConfigs.Config.MAX_QUEUE_TIMEOUT, queueTimeoutSeconds));
            List<String> picked = new ArrayList<>();
            if (playableMaps != null) {
                for (String raw : playableMaps) {
                    String id = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
                    if (ArenaRegistry.rotation().contains(id) && !picked.contains(id)) {
                        picked.add(id);
                    }
                }
            }
            // An empty list means the boot check validated nothing: the lobby
            // offers only RANDOM and no match may start on an unvalidated world.
            playableMaps = List.copyOf(picked);
            gamePorts = gamePorts == null ? Map.of() : Map.copyOf(gamePorts);
            ticketSecret = ticketSecret == null ? "" : ticketSecret.trim();
        }

        public static Settings from(ModConfigs.Config config) {
            return new Settings(
                    config.matchmakingPort,
                    config.minPlayersToStart,
                    config.publicHost,
                    config.gamePort,
                    Map.of(),
                    config.queueTimeoutSeconds,
                    null,
                    config.matchmakingSecret);
        }

        /**
         * The maps this game server can actually start a round on. A map whose
         * arena belongs to another level needs its own server (or subserver);
         * hand it out here and the player would be sent to a match nobody hosts.
         */
        public Settings withPlayableMaps(List<String> maps) {
            return new Settings(this.port, this.minPlayers, this.advertisedHost, this.gamePort,
                    this.gamePorts, this.queueTimeoutSeconds, maps, this.ticketSecret);
        }

        /** The game server port for every hosted map, for a multi-map deployment. */
        public Settings withGamePorts(Map<String, Integer> ports) {
            return new Settings(this.port, this.minPlayers, this.advertisedHost, this.gamePort,
                    ports, this.queueTimeoutSeconds, this.playableMaps, this.ticketSecret);
        }

        /** Where the match on {@code mapId} is played; the local port is the fallback. */
        public int gamePortFor(String mapId) {
            Integer port = this.gamePorts.get(mapId == null ? "" : mapId.trim().toLowerCase(java.util.Locale.ROOT));
            return port == null ? this.gamePort : port;
        }
    }

    public synchronized void start() {
        if (this.running) {
            return;
        }
        this.bossGroup = new NioEventLoopGroup(1);
        this.workerGroup = new NioEventLoopGroup();
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(this.bossGroup, this.workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel channel) {
                            channel.pipeline().addLast(new HttpServerCodec());
                            channel.pipeline().addLast(new HttpObjectAggregator(MAX_HTTP_BODY));
                            channel.pipeline().addLast(new WebSocketServerProtocolHandler("/queue", null, true));
                            channel.pipeline().addLast(new QueueHandler());
                        }
                    });
            ChannelFuture bound = bootstrap.bind(new InetSocketAddress(this.settings.port())).sync();
            this.serverChannel = bound.channel();
            this.boundPort = ((InetSocketAddress) this.serverChannel.localAddress()).getPort();
            this.running = true;
            // The timeout has to fire without a new join, so the queue is swept
            // once a second: it deals the map and starts the match on its own.
            this.queueSweep = this.workerGroup.scheduleAtFixedRate(
                    this::sweepQueue, 1L, 1L, TimeUnit.SECONDS);
            LOGGER.info(
                    "Matchmaking coordinator listening on 0.0.0.0:{} ({} players start, {} s timeout, "
                            + "maps {}, game {}:{})",
                    this.boundPort,
                    this.settings.minPlayers(),
                    this.settings.queueTimeoutSeconds(),
                    this.settings.playableMaps(),
                    this.settings.advertisedHost(),
                    this.settings.gamePort());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            shutdownGroups();
            throw new IllegalStateException("Interrupted while starting the matchmaking coordinator", e);
        } catch (RuntimeException e) {
            shutdownGroups();
            throw e;
        }
    }

    public synchronized void stop() {
        if (!this.running) {
            return;
        }
        this.running = false;
        if (this.queueSweep != null) {
            this.queueSweep.cancel(false);
            this.queueSweep = null;
        }
        if (this.serverChannel != null) {
            this.serverChannel.close().syncUninterruptibly();
            this.serverChannel = null;
        }
        shutdownGroups();
        synchronized (this.lock) {
            this.queue.clear();
            this.tickets.clear();
        }
        LOGGER.info("Matchmaking coordinator stopped");
    }

    @Override
    public void close() {
        stop();
    }

    public synchronized boolean isRunning() {
        return this.running;
    }

        /** The key this lobby signs tickets with; a co-hosted game server verifies with it. */
    public String ticketSecret() {
        return this.ticketSecret;
    }

    /**
     * True while this token names a live ticket of this lobby. The game server
     * calls this when a matched player arrives; the token's signature carries
     * the identity, so an offline-mode server that derived a different UUID from
     * the same name still accepts it (it was rejecting every ticket the moment
     * the lobby and the map shared a process).
     */
    public boolean validateTicket(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        synchronized (this.lock) {
            cleanupTickets();
            return liveAssignment(TicketSigner.verify(this.ticketSecret, token)) != null;
        }
    }

    /** The ticket holding this claim's player, or null when the match is over. */
    private MatchTicket liveAssignment(TicketSigner.Claims claims) {
        if (claims == null || this.claimed.contains(claims.playerId())) {
            return null;
        }
        for (MatchTicket ticket : this.tickets.values()) {
            if (!claims.matchId().equals(ticket.matchId())
                    || !claims.mapId().equals(ticket.mapId())) {
                continue;
            }
            for (Assignment assignment : ticket.assignments()) {
                if (assignment.matches(claims)) {
                    return ticket;
                }
            }
        }
        return null;
    }

    /** One-second sweep: starts a match whose wait has run out, then refreshes seats. */
    private void sweepQueue() {
        if (!this.running) {
            return;
        }
        synchronized (this.lock) {
            cleanupTickets();
            if (this.readyToForm()) {
                formMatch(null);
            }
            // A crashed map never reports /arena/free; close its round instead of
            // showing it as running forever in the console.
            this.adminState.closeOrphans(this.reservations.busyMatches().values());
            broadcastQueue();
        }
    }

    /**
     * True when the queue can deal a match now: enough players and a free map.
     * A short queue waits for players instead of starting a one-sided round, and
     * a group whose maps are all playing waits for one of them to free.
     */
    private boolean readyToForm() {
        return this.queue.size() >= Math.max(1, this.settings.minPlayers()) && candidateMapFree();
    }

    /**
     * Whole seconds until the timeout starts the queue for its longest waiter,
     * 0 when it is full enough to start right away, -1 when nobody is queued.
     */
    private int startsInSeconds() {
        if (this.queue.isEmpty()) {
            return -1;
        }
        // Only a group that can actually be dealt a map counts down; a queue
        // waiting on players or on a busy server reports -1 and says why.
        return queueState() == QueueState.READY ? 0 : -1;
    }

    /**
     * Takes this player's seat out of the ticket once the game server has started
     * or joined their match with it, so the same token cannot start a second one.
     * Only the claimed seat goes: the other players still have to arrive.
     */
    public boolean consumeTicket(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        synchronized (this.lock) {
            cleanupTickets();
            TicketSigner.Claims claims = TicketSigner.verify(this.ticketSecret, token);
            if (liveAssignment(claims) == null) {
                return false;
            }
            // Marked, not removed: every other player of the same match still has
            // to arrive with their own token.
            this.claimed.add(claims.playerId());
            return true;
        }
    }

    private void shutdownGroups() {
        if (this.workerGroup != null) {
            this.workerGroup.shutdownGracefully();
            this.workerGroup = null;
        }
        if (this.bossGroup != null) {
            this.bossGroup.shutdownGracefully();
            this.bossGroup = null;
        }
    }

    // ------------------------------------------------------------------ HTTP

    private void handleHttp(ChannelHandlerContext ctx, FullHttpRequest request) {
        if (!request.decoderResult().isSuccess()) {
            respond(ctx, request, HttpResponseStatus.BAD_REQUEST, error("malformed request"));
            return;
        }
        QueryStringDecoder decoder = new QueryStringDecoder(request.uri());
        String path = decoder.path();
        HttpMethod method = request.method();

        // The operator console: one self-contained page and its JSON API on the
        // same port as the lobby, so the server needs no second listener. The API
        // is loopback-only: it can ban players and rewrite server.properties.
        if (path.equals(AdminApi.PAGE_PATH)) {
            if (method != HttpMethod.GET) {
                respond(ctx, request, HttpResponseStatus.METHOD_NOT_ALLOWED, error("GET /admin"));
                return;
            }
            respondText(ctx, request, HttpResponseStatus.OK,
                    "text/html; charset=utf-8", AdminPage.html());
            return;
        }
        if (path.startsWith(AdminApi.API_PREFIX)) {
            if (!isLoopback(ctx)) {
                respond(ctx, request, HttpResponseStatus.FORBIDDEN,
                        error("the admin console is local-only; open /admin on the server machine"));
                return;
            }
            Map<String, String> params = new LinkedHashMap<>();
            decoder.parameters().forEach((key, values) ->
                    params.put(key, values.isEmpty() ? "" : values.get(0)));
            AdminApi.Response response = this.adminApi.handle(new AdminApi.Request(
                    method.name(), path, params,
                    request.content().toString(StandardCharsets.UTF_8)));
            respondText(ctx, request, HttpResponseStatus.valueOf(response.status()),
                    response.contentType(), response.body());
            return;
        }

        switch (path) {
            case "/health" -> {
                if (method != HttpMethod.GET) {
                    respond(ctx, request, HttpResponseStatus.METHOD_NOT_ALLOWED, error("GET /health"));
                    return;
                }
                respond(ctx, request, HttpResponseStatus.OK, healthJson());
            }
            case "/arena/busy", "/arena/free" -> {
                if (method != HttpMethod.POST) {
                    respond(ctx, request, HttpResponseStatus.METHOD_NOT_ALLOWED, error("POST /arena/busy|free?map=..."));
                    return;
                }
                String map = decoder.parameters().getOrDefault("map", List.of()).stream().findFirst().orElse(null);
                if (map == null || map.isBlank()) {
                    respond(ctx, request, HttpResponseStatus.BAD_REQUEST, error("map is required"));
                    return;
                }
                int port = this.settings.gamePortFor(map);
                if (path.equals("/arena/busy")) {
                    String match = decoder.parameters().getOrDefault("match", List.of()).stream()
                            .findFirst().orElse("unknown");
                    this.reservations.confirmLive(port, match);
                    LOGGER.info("Arena {} (port {}) is playing match {}", map, port, match);
                } else {
                    String finished = this.reservations.busyMatches().get(port);
                    this.reservations.release(port);
                    if (finished != null) {
                        this.adminState.endRound(finished);
                    }
                    LOGGER.info("Arena {} (port {}) is free again", map, port);
                }
                JsonObject ok = new JsonObject();
                ok.addProperty("type", "arena");
                ok.addProperty("map", map);
                ok.addProperty("busy", path.equals("/arena/busy"));
                respond(ctx, request, HttpResponseStatus.OK, ok);
            }
            case "/queue/join" -> {
                if (method != HttpMethod.POST) {
                    respond(ctx, request, HttpResponseStatus.METHOD_NOT_ALLOWED, error("POST /queue/join"));
                    return;
                }
                ClientMessage message = parseBody(request);
                if (message == null) {
                    respond(ctx, request, HttpResponseStatus.BAD_REQUEST, error("expected {\"name\":\"...\"}"));
                    return;
                }
                JoinResult result = join(message.name, message.uuid, message.mapId, null);
                if (result.error() != null) {
                    respond(ctx, request, HttpResponseStatus.BAD_REQUEST, error(result.error()));
                    return;
                }
                respond(ctx, request, HttpResponseStatus.OK, result.payload());
            }
            case "/queue/status" -> {
                if (method != HttpMethod.GET) {
                    respond(ctx, request, HttpResponseStatus.METHOD_NOT_ALLOWED, error("GET /queue/status?uuid=..."));
                    return;
                }
                String raw = decoder.parameters().getOrDefault("uuid", List.of()).stream().findFirst().orElse(null);
                UUID id = parseUuid(raw);
                if (id == null) {
                    respond(ctx, request, HttpResponseStatus.BAD_REQUEST, error("uuid is required"));
                    return;
                }
                JsonObject status = statusJson(id);
                if (status == null) {
                    respond(ctx, request, HttpResponseStatus.NOT_FOUND, error("player is not queued"));
                    return;
                }
                respond(ctx, request, HttpResponseStatus.OK, status);
            }
            default -> respond(ctx, request, HttpResponseStatus.NOT_FOUND, error("unknown path " + path));
        }
    }

    /**
     * The advertised maps a game server has boot-validated and is still
     * serving. A map in {@code b4c.gamePorts} whose world never came up, or
     * whose process has since stopped, is not offered: dealing it would form a
     * match no client can join. An empty result means the lobby can only show
     * RANDOM until a world is ready.
     */
    private List<String> liveMaps() {
        List<String> live = new java.util.ArrayList<>();
        for (String id : ReadyMaps.filter(this.settings.playableMaps())) {
            if (LiveGameServers.isListening(id, this.settings.gamePorts(), this.settings.gamePort())) {
                live.add(id);
            }
        }
        return live;
    }

    public JsonObject healthJson() {
        synchronized (this.lock) {
            JsonObject json = new JsonObject();
            json.addProperty("status", "ok");
            json.addProperty("queued", this.queue.size());
            json.addProperty("minPlayers", this.settings.minPlayers());
            json.addProperty("maxPlayers", MAX_PLAYERS);
            json.addProperty("queueTimeoutSeconds", this.settings.queueTimeoutSeconds());
            json.addProperty("startsIn", startsInSeconds());
            json.addProperty("port", this.boundPort);
            json.addProperty("host", this.settings.advertisedHost());
            json.addProperty("gamePort", this.settings.gamePort());
            // The lobby offers exactly these maps: the ones a boot check validated
            // and whose game servers are declared for this deployment.
            com.google.gson.JsonArray maps = new com.google.gson.JsonArray();
            for (String id : liveMaps()) {
                maps.add(id);
            }
            json.add("maps", maps);
            com.google.gson.JsonArray busy = new com.google.gson.JsonArray();
            for (String matchId : this.reservations.busyMatches().values()) {
                busy.add(matchId);
            }
            json.add("busy", busy);
            return json;
        }
    }

    private ClientMessage parseBody(FullHttpRequest request) {
        String body = request.content().toString(StandardCharsets.UTF_8);
        if (body.isBlank()) {
            return null;
        }
        try {
            ClientMessage message = this.gson.fromJson(body, ClientMessage.class);
            return message == null || message.name == null ? null : message;
        } catch (JsonSyntaxException e) {
            return null;
        }
    }

    private void respond(
            ChannelHandlerContext ctx,
            FullHttpRequest request,
            HttpResponseStatus status,
            JsonObject body) {
        byte[] bytes = this.gson.toJson(body).getBytes(StandardCharsets.UTF_8);
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.wrappedBuffer(bytes));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=utf-8");
        HttpUtil.setContentLength(response, bytes.length);
        boolean keepAlive = HttpUtil.isKeepAlive(request);
        if (keepAlive) {
            response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
        }
        ChannelFuture future = ctx.writeAndFlush(response);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    /** Writes a page or an API body with its own content type. */
    private void respondText(ChannelHandlerContext ctx, FullHttpRequest request,
                             HttpResponseStatus status, String contentType, String body) {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        FullHttpResponse response = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1, status, Unpooled.wrappedBuffer(bytes));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, contentType);
        HttpUtil.setContentLength(response, bytes.length);
        boolean keepAlive = HttpUtil.isKeepAlive(request);
        if (keepAlive) {
            response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.KEEP_ALIVE);
        }
        ChannelFuture future = ctx.writeAndFlush(response);
        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    private static boolean isLoopback(ChannelHandlerContext ctx) {
        if (!(ctx.channel().remoteAddress() instanceof InetSocketAddress address)) {
            return false;
        }
        return address.getAddress() != null && address.getAddress().isLoopbackAddress();
    }

    // ------------------------------------------------------------- WebSocket

    private void handleWebSocket(ChannelHandlerContext ctx, String text) {
        ClientMessage message;
        try {
            message = this.gson.fromJson(text, ClientMessage.class);
        } catch (JsonSyntaxException e) {
            ctx.writeAndFlush(frame(error("malformed json")));
            return;
        }
        if (message == null || message.type == null) {
            ctx.writeAndFlush(frame(error("type is required")));
            return;
        }
        switch (message.type) {
            case "join" -> {
                JoinResult result = join(message.name, message.uuid, message.mapId, ctx.channel());
                if (result.error() != null) {
                    ctx.writeAndFlush(frame(error(result.error())));
                    return;
                }
                if (result.payload() != null) {
                    ctx.writeAndFlush(frame(result.payload()));
                }
            }
            case "leave" -> {
                UUID id = ctx.channel().attr(PLAYER_ID).get();
                if (id != null) {
                    leave(id);
                    ctx.channel().attr(PLAYER_ID).set(null);
                }
                ctx.writeAndFlush(frame(left()));
            }
            case "ping" -> ctx.writeAndFlush(frame(pong()));
            default -> ctx.writeAndFlush(frame(error("unknown type " + message.type)));
        }
    }

    private TextWebSocketFrame frame(JsonObject body) {
        return new TextWebSocketFrame(this.gson.toJson(body));
    }

    private void leaveChannel(Channel channel) {
        UUID id = channel.attr(PLAYER_ID).get();
        if (id != null) {
            leave(id);
            channel.attr(PLAYER_ID).set(null);
        }
    }

    // ------------------------------------------------------------ queue core

    private JoinResult join(String rawName, String rawUuid, String rawMap, Channel channel) {
        String name = sanitizeName(rawName);
        if (name == null) {
            return JoinResult.failure("name is required (1-" + MAX_NAME_LENGTH + " printable characters)");
        }
        UUID channelId = channel == null ? null : channel.attr(PLAYER_ID).get();
        UUID id;
        if (channelId != null) {
            id = channelId;
        } else if (rawUuid == null || rawUuid.isBlank()) {
            id = UUID.randomUUID();
        } else {
            id = parseUuid(rawUuid);
            if (id == null) {
                return JoinResult.failure("uuid is malformed");
            }
        }

        synchronized (this.lock) {
            cleanupTickets();
            if (this.adminState.isBanned(id, name)) {
                // The queue is the only door that issues a ticket, so refusing the
                // join here is what a ban means for a match nobody can walk into.
                return JoinResult.failure("this player is banned from the lobby");
            }
            if (this.tickets.containsKey(id)) {
                JsonObject match = matchJson(this.tickets.get(id), id);
                return JoinResult.matched(match);
            }
            if (!this.queue.containsKey(id) && this.queue.size() >= MAX_PLAYERS) {
                return JoinResult.failure("queue is full");
            }
            QueuedPlayer player = this.queue.computeIfAbsent(id, key -> new QueuedPlayer(key, name));
            player.name = name;
            player.mapId = normalizeMap(rawMap);
            if (channel != null) {
                player.channel = channel;
                channel.attr(PLAYER_ID).set(id);
            }
            if (this.readyToForm()) {
                formMatch(channel);
                MatchTicket ticket = this.tickets.get(id);
                if (ticket != null) {
                    return JoinResult.matched(matchJson(ticket, id));
                }
            }
            broadcastQueue();
            JsonObject queued = queuedJson(id);
            return new JoinResult(queued, null);
        }
    }

    private void leave(UUID id) {
        synchronized (this.lock) {
            QueuedPlayer removed = this.queue.remove(id);
            if (removed != null) {
                broadcastQueue();
            }
        }
    }

    private JsonObject statusJson(UUID id) {
        synchronized (this.lock) {
            cleanupTickets();
            MatchTicket ticket = this.tickets.get(id);
            if (ticket != null) {
                return matchJson(ticket, id);
            }
            if (this.queue.containsKey(id)) {
                return queuedJson(id);
            }
            return null;
        }
    }

    /**
     * What a queued client is told. {@code state} is why it is not starting, so
     * the lobby never shows a zero-second countdown that does nothing.
     */
    private JsonObject queuedJson(UUID id) {
        QueueState state = queueState();
        JsonObject json = new JsonObject();
        json.addProperty("type", "queued");
        json.addProperty("playerId", id.toString());
        json.addProperty("count", this.queue.size());
        json.addProperty("needed", this.settings.minPlayers());
        json.addProperty("position", positionOf(id));
        json.addProperty("timeout", this.settings.queueTimeoutSeconds());
        json.addProperty("state", state.name());
        json.addProperty("startsIn", state == QueueState.READY ? 0 : -1);
        return json;
    }

    /** Why the queue is waiting: too few players, every candidate map taken, or ready. */
    public enum QueueState {
        WAITING_FOR_PLAYERS,
        SERVER_BUSY,
        READY
    }

    private QueueState queueState() {
        if (this.queue.size() < Math.max(1, this.settings.minPlayers())) {
            return QueueState.WAITING_FOR_PLAYERS;
        }
        return candidateMapFree() ? QueueState.READY : QueueState.SERVER_BUSY;
    }

    /**
     * Whether the group could be dealt a map right now, without consuming the
     * rotation: an explicit choice has to be free, otherwise any live map will do.
     */
    private boolean candidateMapFree() {
        for (QueuedPlayer player : this.queue.values()) {
            if (player.mapId != null && !player.mapId.isBlank()
                    && liveMaps().contains(player.mapId)) {
                return !this.reservations.isBusy(this.settings.gamePortFor(player.mapId));
            }
        }
        for (String mapId : liveMaps()) {
            if (!this.reservations.isBusy(this.settings.gamePortFor(mapId))) {
                return true;
            }
        }
        return false;
    }

    private JsonObject left() {
        JsonObject json = new JsonObject();
        json.addProperty("type", "left");
        return json;
    }

    private JsonObject pong() {
        JsonObject json = new JsonObject();
        json.addProperty("type", "pong");
        return json;
    }

    private JsonObject error(String message) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "error");
        json.addProperty("message", message);
        return json;
    }

    private int positionOf(UUID id) {
        int position = 0;
        for (UUID queuedId : this.queue.keySet()) {
            position++;
            if (queuedId.equals(id)) {
                return position;
            }
        }
        return -1;
    }

    private void broadcastQueue() {
        for (QueuedPlayer player : this.queue.values()) {
            if (player.channel != null && player.channel.isActive()) {
                player.channel.writeAndFlush(frame(queuedJson(player.id)));
            }
        }
    }

    /**
     * Takes the first {@code minPlayers}..12 queued players, assigns alternating
     * teams (attackers first), rotates the map and pushes {@code match_found} to
     * every connected client.
     */
    private void formMatch(Channel exclude) {
        formMatch(exclude, null, Math.max(1, this.settings.minPlayers()));
    }

    /**
     * Deals a round and returns its id, or null when it cannot start.
     *
     * <p>The operator console forces a map and a one-player minimum; the queue
     * itself keeps the configured minimum and the shuffled rotation.
     */
    private String formMatch(Channel exclude, String forcedMap, int minimum) {
        List<QueuedPlayer> matched = new ArrayList<>();
        for (QueuedPlayer player : this.queue.values()) {
            matched.add(player);
            if (matched.size() == MAX_PLAYERS) {
                break;
            }
        }
        if (matched.size() < Math.max(1, minimum)) {
            // A lone player is not a match: forming one dropped them into a
            // one-sided round that could only run out the clock.
            return null;
        }

        String mapId = forcedMap == null ? preferredMap(matched) : forcedMap;
        if (mapId == null || !liveMaps().contains(mapId)) {
            LOGGER.warn("No validated map is ready; refusing to start a match");
            return null;
        }
        int gamePort = this.settings.gamePortFor(mapId);
        if (this.reservations.isBusy(gamePort)) {
            return null;
        }
        String matchId = UUID.randomUUID().toString();
        // Held from this instant, not from the first client's arrival: the gap
        // between the deal and the first seat is where a second group used to be
        // sent to the same busy server.
        this.reservations.reserveAtDeal(gamePort, matchId);
        List<Assignment> assignments = new ArrayList<>(matched.size());
        for (int i = 0; i < matched.size(); i++) {
            QueuedPlayer player = matched.get(i);
            assignments.add(new Assignment(player.id, player.name, Team.forSeat(i).role()));
            this.queue.remove(player.id);
        }
        MatchTicket ticket = new MatchTicket(
                matchId, mapId, assignments, System.currentTimeMillis() + TICKET_TTL_MILLIS);
        for (Assignment assignment : assignments) {
            this.tickets.put(assignment.id(), ticket);
        }

        LOGGER.info("Match {} formed on {} for {} players ({} attackers / {} defenders)",
                matchId,
                mapId,
                assignments.size(),
                assignments.stream().filter(a -> a.team().equals("ATTACKERS")).count(),
                assignments.stream().filter(a -> a.team().equals("DEFENDERS")).count());

        // The console's round history: who played, on what, and when it started.
        List<AdminState.RoundPlayer> recorded = new ArrayList<>(assignments.size());
        for (Assignment assignment : assignments) {
            AdminState.RoundPlayer player = new AdminState.RoundPlayer();
            player.name = assignment.name();
            player.uuid = assignment.id().toString();
            player.team = assignment.team();
            recorded.add(player);
        }
        this.adminState.startRound(matchId, mapId, recorded);

        for (int i = 0; i < matched.size(); i++) {
            QueuedPlayer player = matched.get(i);
            if (player.channel != null && player.channel != exclude && player.channel.isActive()) {
                player.channel.writeAndFlush(frame(matchJson(ticket, player.id)));
            }
        }
        broadcastQueue();
        return matchId;
    }

    private JsonObject matchJson(MatchTicket ticket, UUID playerId) {
        Assignment own = ticket.assignment(playerId);
        JsonObject json = new JsonObject();
        json.addProperty("type", "match_found");
        json.addProperty("matchId", ticket.matchId());
        json.addProperty("countdown", COUNTDOWN_SECONDS);
        json.addProperty("mapId", ticket.mapId());
        json.addProperty("team", own == null ? "SPECTATOR" : own.team());
        json.addProperty("host", this.settings.advertisedHost());
        json.addProperty("port", this.settings.gamePortFor(ticket.mapId()));
        json.addProperty("token", TicketSigner.sign(this.ticketSecret, ticket.matchId(),
                ticket.mapId(), playerId, own == null ? "SPECTATOR" : own.team(),
                ticket.expiresAt(), own == null ? "" : own.name()));
        JsonArray players = new JsonArray();
        for (Assignment assignment : ticket.assignments()) {
            JsonObject row = new JsonObject();
            row.addProperty("name", assignment.name());
            row.addProperty("uuid", assignment.id().toString());
            row.addProperty("team", assignment.team());
            players.add(row);
        }
        json.add("players", players);
        return json;
    }

    private void cleanupTickets() {
        long now = System.currentTimeMillis();
        this.tickets.entrySet().removeIf(entry -> entry.getValue().expiresAt() < now);
        this.claimed.removeIf(id -> this.tickets.values().stream()
                .noneMatch(ticket -> ticket.assignment(id) != null));
    }

    private static String sanitizeName(String raw) {
        if (raw == null) {
            return null;
        }
        String name = raw.replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            return null;
        }
        return name;
    }

    private static UUID parseUuid(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.length() != 36) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ admin

    /** The local operator API this coordinator serves. */
    public AdminApi adminApi() {
        return this.adminApi;
    }

    /**
     * Deals a round from the queue right now, ignoring the player minimum.
     * Returns the new match id, or null when the queue or the map cannot start.
     */
    public String adminStartRound(String mapId) {
        synchronized (this.lock) {
            cleanupTickets();
            if (this.queue.isEmpty()) {
                return null;
            }
            String forced = null;
            if (mapId != null && !mapId.isBlank()) {
                forced = mapId.trim().toLowerCase(java.util.Locale.ROOT);
                if (!liveMaps().contains(forced)) {
                    return null;
                }
            }
            return formMatch(null, forced, 1);
        }
    }

    /** Frees the port a round holds and closes it in the operator's history. */
    public boolean adminEndRound(String matchId) {
        if (matchId == null || matchId.isBlank()) {
            return false;
        }
        synchronized (this.lock) {
            Integer port = null;
            for (Map.Entry<Integer, String> entry : this.reservations.busyMatches().entrySet()) {
                if (matchId.equals(entry.getValue())) {
                    port = entry.getKey();
                    break;
                }
            }
            if (port == null) {
                return false;
            }
            this.reservations.release(port);
            this.adminState.endRound(matchId);
            broadcastQueue();
            LOGGER.info("Operator closed match {} on port {}", matchId, port);
            return true;
        }
    }

    /** Removes one queued player by name or uuid; true when one was found. */
    public boolean adminKick(String player) {
        if (player == null || player.isBlank()) {
            return false;
        }
        String key = player.trim();
        synchronized (this.lock) {
            UUID found = null;
            for (QueuedPlayer queued : this.queue.values()) {
                if (queued.name.equalsIgnoreCase(key) || queued.id.toString().equalsIgnoreCase(key)) {
                    found = queued.id;
                    break;
                }
            }
            if (found == null) {
                return false;
            }
            this.queue.remove(found);
            broadcastQueue();
            return true;
        }
    }

    /** Empties the queue; returns how many players were waiting. */
    public int adminClearQueue() {
        synchronized (this.lock) {
            int removed = this.queue.size();
            this.queue.clear();
            broadcastQueue();
            return removed;
        }
    }

    /** Adapts the live lobby to {@link AdminApi.Host}. */
    private final class AdminHost implements AdminApi.Host {
        @Override
        public JsonObject lobbyHealth() {
            return healthJson();
        }

        @Override
        public List<JsonObject> queuedPlayers() {
            synchronized (MatchmakingCoordinatorServer.this.lock) {
                List<JsonObject> rows = new ArrayList<>();
                long now = System.currentTimeMillis();
                for (QueuedPlayer player : MatchmakingCoordinatorServer.this.queue.values()) {
                    JsonObject row = new JsonObject();
                    row.addProperty("player", player.name);
                    row.addProperty("uuid", player.id.toString());
                    row.addProperty("map", player.mapId);
                    row.addProperty("seconds", Math.max(0L, (now - player.queuedAt) / 1000L));
                    rows.add(row);
                }
                return rows;
            }
        }

        @Override
        public List<JsonObject> liveMatches() {
            synchronized (MatchmakingCoordinatorServer.this.lock) {
                List<JsonObject> rows = new ArrayList<>();
                for (Map.Entry<Integer, String> entry
                        : MatchmakingCoordinatorServer.this.reservations.busyMatches().entrySet()) {
                    JsonObject row = new JsonObject();
                    row.addProperty("matchId", entry.getValue());
                    row.addProperty("port", entry.getKey());
                    String mapId = mapIdFor(entry.getValue());
                    row.addProperty("mapId", mapId);
                    row.addProperty("mapName", MapCatalog.displayName(mapId));
                    JsonArray players = new JsonArray();
                    for (MatchTicket ticket : MatchmakingCoordinatorServer.this.tickets.values()) {
                        if (!ticket.matchId().equals(entry.getValue())) {
                            continue;
                        }
                        for (Assignment assignment : ticket.assignments()) {
                            JsonObject player = new JsonObject();
                            player.addProperty("name", assignment.name());
                            player.addProperty("team", assignment.team());
                            players.add(player);
                        }
                        break;
                    }
                    row.add("players", players);
                    rows.add(row);
                }
                return rows;
            }
        }

        @Override
        public String startRound(String mapId) {
            return adminStartRound(mapId);
        }

        @Override
        public boolean endRound(String matchId) {
            return adminEndRound(matchId);
        }

        @Override
        public boolean kick(String player) {
            return adminKick(player);
        }

        @Override
        public int clearQueue() {
            return adminClearQueue();
        }

        /** The map a match runs on: its ticket's map, else the port's declaration. */
        private String mapIdFor(String matchId) {
            for (MatchTicket ticket : MatchmakingCoordinatorServer.this.tickets.values()) {
                if (ticket.matchId().equals(matchId)) {
                    return ticket.mapId();
                }
            }
            for (Map.Entry<String, Integer> entry
                    : MatchmakingCoordinatorServer.this.settings.gamePorts().entrySet()) {
                for (Map.Entry<Integer, String> busy
                        : MatchmakingCoordinatorServer.this.reservations.busyMatches().entrySet()) {
                    if (entry.getValue().equals(busy.getKey())) {
                        return entry.getKey();
                    }
                }
            }
            return "";
        }
    }

    // ---------------------------------------------------------------- types

    private record Assignment(UUID id, String name, String team) {
        /** Identity the ticket proves: online UUID, or the name offline mode keeps. */
        boolean matches(TicketSigner.Claims claims) {
            return this.id.equals(claims.playerId())
                    || (!claims.playerName().isBlank()
                    && this.name.equalsIgnoreCase(claims.playerName()));
        }
    }

    private record MatchTicket(
            String matchId,
            String mapId,
            List<Assignment> assignments,
            long expiresAt) {
        Assignment assignment(UUID id) {
            for (Assignment assignment : this.assignments) {
                if (assignment.id().equals(id)) {
                    return assignment;
                }
            }
            return null;
        }

    }

    /**
     * The queue's one map choice: every explicit live card must agree, otherwise
     * the ticket falls back to the shuffled bag. This is what makes both clients
     * converge even when their chooser cards were different.
     */
    private String preferredMap(List<QueuedPlayer> matched) {
        List<String> requested = new ArrayList<>();
        for (QueuedPlayer player : matched) {
            requested.add(player.mapId);
        }
        return MapDeal.resolveAll(requested, liveMaps(), this::nextMap);
    }

    /**
     * Deals the next map from a shuffled bag, so a map never repeats until every
     * other map has been played once; a refill is reshuffled if it would open
     * with the map that was just dealt.
     */
    private String nextMap() {
        List<String> rotation = liveMaps();
        if (rotation.isEmpty()) {
            return null;
        }
        if (this.mapBag.isEmpty()) {
            List<String> refill = new ArrayList<>(rotation);
            Collections.shuffle(refill);
            if (refill.size() > 1 && refill.get(0).equals(this.lastMapId)) {
                Collections.swap(refill, 0, 1);
            }
            this.mapBag.addAll(refill);
        }
        this.lastMapId = this.mapBag.pollFirst();
        return this.lastMapId;
    }

    private static String normalizeMap(String rawMap) {
        if (rawMap == null || rawMap.isBlank()) {
            return "";
        }
        String candidate = rawMap.trim().toLowerCase(java.util.Locale.ROOT);
        return ArenaRegistry.isKnown(candidate) ? ArenaRegistry.normalize(candidate) : "";
    }

    private static final class QueuedPlayer {
        final UUID id;
        final long queuedAt = System.currentTimeMillis();
        String name;
        String mapId = "";
        Channel channel;

        QueuedPlayer(UUID id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static final class ClientMessage {
        String type;
        String name;
        String uuid;
        String mapId;
    }

    private record JoinResult(JsonObject payload, String error) {
        static JoinResult failure(String message) {
            return new JoinResult(null, message);
        }

        static JoinResult matched(JsonObject payload) {
            return new JoinResult(payload, null);
        }
    }

    private final class QueueHandler extends SimpleChannelInboundHandler<Object> {
        @Override
        protected void channelRead0(ChannelHandlerContext ctx, Object message) {
            if (message instanceof FullHttpRequest request) {
                handleHttp(ctx, request);
            } else if (message instanceof TextWebSocketFrame frame) {
                handleWebSocket(ctx, frame.text());
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            leaveChannel(ctx.channel());
            ctx.fireChannelInactive();
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            LOGGER.debug("Matchmaking connection error: {}", cause.toString());
            ctx.close();
        }
    }
}
