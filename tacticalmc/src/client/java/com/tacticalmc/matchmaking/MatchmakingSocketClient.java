package com.tacticalmc.matchmaking;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.netty.bootstrap.Bootstrap;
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
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.HttpClientCodec;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketClientProtocolHandler;
import io.netty.handler.codec.http.websocketx.WebSocketVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Client end of the pre-join matchmaking queue: opens a WebSocket to
 * {@code ws://host:port/queue} on the coordinator, sends the {@code join}
 * frame and mirrors every answer into a {@link ClientMatchCache}.
 *
 * <p>Connecting never blocks the caller; frames arrive on the Netty thread and
 * {@link #tick()} keeps the socket warm with periodic {@code ping} frames.
 * Both callbacks of {@link Listener} therefore run off the render thread and
 * must hand work back with {@code MinecraftClient#execute}.
 */
public final class MatchmakingSocketClient implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-matchmaking-client");
    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int MAX_FRAME_BYTES = 64 * 1024;
    private static final long PING_INTERVAL_MILLIS = 15_000L;
    private static final String QUEUE_PATH = "/queue";

    /** Socket events. Both run on the Netty event loop, never on the render thread. */
    public interface Listener {
        /** A {@code match_found} frame arrived; the cache already holds the ticket. */
        void onMatchFound(ClientMatchCache.MatchTicket ticket);

        /** The socket died or the coordinator refused us; the cache says why. */
        void onDisconnected(String reason);
    }

    private final ClientMatchCache cache;
    private final Listener listener;
    private final String host;
    private final int port;
    private final String playerName;
    private final UUID playerId;
    private final String preferredMap;
    private final Gson gson = new Gson();

    private EventLoopGroup group;
    private Channel channel;
    private boolean closed;
    private boolean terminated;
    private boolean handshaken;
    private long lastPingAt;

    public MatchmakingSocketClient(
            ClientMatchCache cache,
            Listener listener,
            String host,
            int port,
            String playerName,
            UUID playerId,
            String preferredMap) {
        if (cache == null || listener == null) {
            throw new IllegalArgumentException("cache and listener are required");
        }
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("matchmaking host is blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("matchmaking port out of range: " + port);
        }
        if (playerName == null || playerName.isBlank()) {
            throw new IllegalArgumentException("player name is required");
        }
        this.cache = cache;
        this.listener = listener;
        this.host = host.trim();
        this.port = port;
        this.playerName = playerName.trim();
        this.playerId = playerId == null ? UUID.randomUUID() : playerId;
        this.preferredMap = preferredMap == null ? "" : preferredMap.trim();
    }

    /** Opens the socket and sends {@code join} once the handshake completes. */
    public synchronized void connect() {
        if (this.group != null || this.closed) {
            return;
        }
        this.cache.markConnecting();
        this.terminated = false;
        this.handshaken = false;
        this.lastPingAt = System.currentTimeMillis();

        URI uri = URI.create("ws://" + uriHost() + ":" + this.port + QUEUE_PATH);
        this.group = new NioEventLoopGroup(1);
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(this.group)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MILLIS)
                .option(ChannelOption.TCP_NODELAY, true)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel socketChannel) {
                        socketChannel.pipeline().addLast(new HttpClientCodec());
                        socketChannel.pipeline().addLast(new HttpObjectAggregator(MAX_FRAME_BYTES));
                        socketChannel.pipeline().addLast(new WebSocketClientProtocolHandler(
                                uri, WebSocketVersion.V13, null, false, new DefaultHttpHeaders(), MAX_FRAME_BYTES));
                        socketChannel.pipeline().addLast(new QueueHandler());
                    }
                });

        ChannelFuture future = bootstrap.connect(this.host, this.port);
        future.addListener((ChannelFutureListener) result -> {
            if (!result.isSuccess()) {
                fail("could not reach the matchmaking coordinator at " + endpoint() + " (" + describe(result.cause()) + ")");
                return;
            }
            this.channel = result.channel();
            this.channel.closeFuture().addListener((ChannelFutureListener) ignored -> {
                if (!this.closed && !this.terminated) {
                    fail("the matchmaking coordinator closed the connection");
                }
            });
        });
    }

    /** True once the WebSocket handshake completed and the socket is live. */
    public boolean isConnected() {
        Channel active = this.channel;
        return this.handshaken && active != null && active.isActive();
    }

    public synchronized boolean isClosed() {
        return this.closed || this.terminated;
    }

    /** {@code host:port} of the coordinator, for status text. */
    public String endpoint() {
        return this.host + ":" + this.port;
    }

    /**
     * Keeps the queue socket alive: sends a {@code ping} frame every fifteen
     * seconds. Call once per client tick; safe to call at any time.
     */
    public void tick() {
        Channel active = this.channel;
        if (this.closed || active == null || !active.isActive() || !this.handshaken) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastPingAt < PING_INTERVAL_MILLIS) {
            return;
        }
        this.lastPingAt = now;
        JsonObject ping = new JsonObject();
        ping.addProperty("type", "ping");
        active.writeAndFlush(new TextWebSocketFrame(this.gson.toJson(ping)));
    }

    /** Leaves the queue and shuts the socket down. Idempotent. */
    @Override
    public synchronized void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        Channel active = this.channel;
        if (active != null && active.isActive() && this.handshaken) {
            JsonObject leave = new JsonObject();
            leave.addProperty("type", "leave");
            active.writeAndFlush(new TextWebSocketFrame(this.gson.toJson(leave)));
        }
        shutdown();
    }

    private void sendJoin() {
        if (this.channel == null || !this.channel.isActive()) {
            return;
        }
        JsonObject join = new JsonObject();
        join.addProperty("type", "join");
        join.addProperty("name", this.playerName);
        join.addProperty("uuid", this.playerId.toString());
        if (!this.preferredMap.isBlank()) {
            join.addProperty("mapId", this.preferredMap);
        }
        this.channel.writeAndFlush(new TextWebSocketFrame(this.gson.toJson(join)));
    }

    /** Records the failure once, notifies the listener and releases the loop. */
    private synchronized void fail(String reason) {
        if (this.terminated || this.closed) {
            return;
        }
        this.terminated = true;
        this.handshaken = false;
        LOGGER.warn("Matchmaking client stopped: {}", reason);
        // A dealt match ends the queue: the coordinator closes the socket once
        // the ticket is on its way, and that close is success, not failure. The
        // ticket cache owns the handoff from that point, so never wipe it here.
        if (this.cache.ticket() == null) {
            this.cache.markDisconnected(reason);
            try {
                this.listener.onDisconnected(reason);
            } catch (RuntimeException e) {
                LOGGER.warn("Matchmaking listener threw while handling a disconnect", e);
            }
        }
        shutdown();
    }

    private void shutdown() {
        if (this.channel != null) {
            this.channel.close();
            this.channel = null;
        }
        if (this.group != null) {
            this.group.shutdownGracefully(0L, 2L, TimeUnit.SECONDS);
            this.group = null;
        }
        this.handshaken = false;
    }

    /** Round brackets around IPv6 literals would break the handshake URI. */
    private String uriHost() {
        return this.host.indexOf(':') >= 0 && !this.host.startsWith("[") ? "[" + this.host + "]" : this.host;
    }

    private static String describe(Throwable cause) {
        if (cause == null) {
            return "connection refused";
        }
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }

    private final class QueueHandler extends SimpleChannelInboundHandler<Object> {
        @Override
        public void userEventTriggered(ChannelHandlerContext ctx, Object event) throws Exception {
            if (event == WebSocketClientProtocolHandler.ClientHandshakeStateEvent.HANDSHAKE_COMPLETE) {
                handshaken = true;
                lastPingAt = System.currentTimeMillis();
                sendJoin();
            } else if (event == WebSocketClientProtocolHandler.ClientHandshakeStateEvent.HANDSHAKE_TIMEOUT) {
                fail("the matchmaking coordinator did not complete the WebSocket handshake");
            }
            super.userEventTriggered(ctx, event);
        }

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, Object message) {
            if (!(message instanceof TextWebSocketFrame frame)) {
                return;
            }
            if (cache.apply(frame.text()) && cache.ticket() != null) {
                ClientMatchCache.MatchTicket found = cache.ticket();
                LOGGER.info("Match {} found: map {}, team {}, {} players, joining {}",
                        found.matchId(), found.mapId(), found.team(), found.players().size(), found.addressLabel());
                try {
                    listener.onMatchFound(found);
                } catch (RuntimeException e) {
                    LOGGER.warn("Matchmaking listener threw while handling a match", e);
                }
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) throws Exception {
            if (!closed && !terminated) {
                fail("the connection to the matchmaking coordinator was lost");
            }
            super.channelInactive(ctx);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            LOGGER.debug("Matchmaking socket error: {}", cause.toString());
            ctx.close();
        }
    }
}
