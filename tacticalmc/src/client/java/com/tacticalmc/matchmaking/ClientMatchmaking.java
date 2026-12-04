package com.tacticalmc.matchmaking;

import com.tacticalmc.config.ModConfigs;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.MatchJoinC2SPacket;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Client entry point for matchmaking. Holds the one socket and cache pair,
 * reads the coordinator address from {@code ModConfigs} and turns a
 * {@code match_found} frame into the 3-2-1 countdown screen.
 *
 * <p>The lobby screen (Task 08) starts a queue with
 * {@link #startQueueing(Screen)} and can abandon it with
 * {@link #cancelQueueing()}.
 */
@Environment(EnvType.CLIENT)
public final class ClientMatchmaking implements MatchmakingSocketClient.Listener {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-matchmaking-client");
    private static final ClientMatchmaking INSTANCE = new ClientMatchmaking();

    private final ClientMatchCache cache = new ClientMatchCache();
    private MatchmakingSocketClient socket;
    private Screen returnScreen;
    private boolean tickHookInstalled;
    /** The arena sent match state, so this client is really seated. */
    public void onSeatConfirmed() {
        this.cache.markSeatConfirmed();
    }

    /**
     * A ticket the arena never accepted used to leave the player standing in the
     * world with no HUD and no way back. If no match state follows the ticket,
     * leave the arena and say why instead of standing there.
     */
    private void checkSeatWatchdog() {
        if (!this.cache.seatTimedOut(SEAT_TIMEOUT_MILLIS)) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        this.cache.abandonHandoff();
        if (client != null && client.getNetworkHandler() != null) {
            client.getNetworkHandler().getConnection().disconnect(Text.literal(
                    "B4C: the arena did not accept your ticket. Queue again from the B4C Lobby."));
        }
    }

    /** How long the arena has to prove it seated this client before we leave. */
    private long wrongArenaSince;
    private static final long SEAT_TIMEOUT_MILLIS = 20_000L;
    private static final long WRONG_ARENA_GRACE_MILLIS = 8_000L;

    private ClientMatchmaking() {
    }

    public static ClientMatchmaking get() {
        return INSTANCE;
    }

    public ClientMatchCache cache() {
        return this.cache;
    }

    public boolean isQueueing() {
        return this.socket != null && !this.socket.isClosed();
    }

        /**
     * Opens the queue for the local player. The coordinator address comes from
     * {@code config/tacticalmc.json}.
     *
     * @param parent screen to return to if the match connection fails
     */
    public void startQueueing(Screen parent) {
        startQueueing(parent, "");
    }

    /**
     * Opens the queue with a preferred map. The coordinator uses it when the
     * queue forms, and falls back to its normal rotation if the map is unknown.
     */
    public void startQueueing(Screen parent, String preferredMap) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        if (this.socket != null) {
            if (!this.socket.isClosed()) {
                return;
            }
            // A dead socket must never swallow FIND MATCH.
            releaseSocket();
        }
        installTickHook();
        ModConfigs.Config config = ModConfigs.get();
        String name = client.getSession().getUsername();
        UUID id = client.getSession().getUuidOrNull();
        if (id == null) {
            id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        }
        this.returnScreen = parent != null ? parent : client.currentScreen;
        this.cache.reset();
        MatchmakingSocketClient created = new MatchmakingSocketClient(
                this.cache, this, config.matchmakingHost, config.matchmakingPort, name, id, preferredMap);
        this.socket = created;
        LOGGER.info("Joining the matchmaking queue at {} (map {})", created.endpoint(),
                preferredMap == null || preferredMap.isBlank() ? "rotation" : preferredMap);
        created.connect();
    }

    /** Leaves the queue and forgets the match. */
    public void cancelQueueing() {
        releaseSocket();
        this.cache.reset();
    }

    /**
     * The game server dropped this client. A finished match leaves the last
     * {@code match_found} frame in the cache, which would leave the lobby
     * advertising a match that no longer exists; reset it so FIND MATCH works.
     */
    public void onGameDisconnected() {
        if (this.socket != null) {
            return;
        }
        // The cache keeps the ticket across the lobby-to-arena handoff and
        // clears it on any other disconnect; the rule lives with the ticket.
        this.cache.onServerDisconnected("matchmaking connection lost");
    }

    /** Closes the queue socket but keeps the match ticket, including its token. */
    public void releaseSocket() {
        MatchmakingSocketClient active = this.socket;
        this.socket = null;
        if (active != null) {
            active.close();
        }
    }

    @Override
    public void onMatchFound(ClientMatchCache.MatchTicket ticket) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        client.execute(() -> {
            Screen parent = this.returnScreen != null ? this.returnScreen : client.currentScreen;
            if (client.currentScreen instanceof MatchCountdownScreen) {
                return;
            }
            client.setScreen(new MatchCountdownScreen(this.cache, parent));
        });
    }

    @Override
    public void onDisconnected(String reason) {
        if (this.cache.ticket() != null) {
            // The queue ended because a match was dealt; the countdown owns it.
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        client.execute(() -> {
            if (client.currentScreen instanceof MatchCountdownScreen countdown) {
                client.setScreen(countdown.parentScreen());
            }
        });
    }

    private void installTickHook() {
        if (this.tickHookInstalled) {
            return;
        }
        this.tickHookInstalled = true;
        ClientTickEvents.END_CLIENT_TICK.register(ignored -> onClientTick());
    }

    /**
     * A match connection that ended back at the title must not freeze the lobby.
     * Only the title screen proves the attempt is over: the connect, download
     * and terrain screens can last a long time on a software renderer, and
     * clearing the ticket there is exactly what stranded the second player.
     */
    private void recoverAbandonedMatchJoin() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player != null || this.cache.handoffSent()
                || this.cache.phase() != ClientMatchCache.Phase.CONNECTING_TO_MATCH) {
            return;
        }
        if (client.currentScreen instanceof TitleScreen) {
            this.cache.reset();
        }
    }

    private void onClientTick() {
        recoverAbandonedMatchJoin();
        sendTicketIfConnected();
        checkSeatWatchdog();
        MatchmakingSocketClient active = this.socket;
        if (active == null) {
            return;
        }
        if (active.isClosed()) {
            this.socket = null;
            return;
        }
        active.tick();
    }

    /**
     * Once the countdown has connected us to the game server, hand it the ticket
     * the coordinator dealt: that is what tells the server which match and map to
     * start, instead of leaving the player standing in the lobby.
     */
    /** True when the live connection is the game port this ticket is addressed to. */
    private static boolean onArenaPort(MinecraftClient client, ClientMatchCache.MatchTicket ticket) {
        if (client.getNetworkHandler() == null || client.getNetworkHandler().getConnection() == null) {
            return false;
        }
        java.net.SocketAddress address = client.getNetworkHandler().getConnection().getAddress();
        return address instanceof java.net.InetSocketAddress inet && inet.getPort() == ticket.port();
    }

    private void sendTicketIfConnected() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.getNetworkHandler() == null) {
            return;
        }
        // The map intro is a four-second card over a flythrough. Handing the
        // ticket over while the arena is still streaming covered that card with
        // the loading screen, so the player never saw the brief the footage
        // shows. The ticket is the client's "I am in the world" signal; waiting
        // for the loading screen to close starts the match when the player can
        // actually see it.
        if (com.tacticalmc.ui.loading.LoadingScreenController.get().isActive()) {
            return;
        }
        // The cache owns the ticket and the sent flag: one object decides what
        // the arena is handed, and only once. A ticket is addressed to one game
        // port, so it is never handed to whichever server the player happens to
        // be on while the countdown screen is still connecting.
        ClientMatchCache.MatchTicket pending = this.cache.pendingTicket();
        if (pending == null) {
            this.wrongArenaSince = 0L;
            return;
        }
        if (!onArenaPort(client, pending)) {
            // Some deployments put the game server behind a port forward, where
            // the port this client dialled differs from the advertised game port.
            // The ticket is never spent on a guess: after a short grace the client
            // leaves instead of standing in the arena unseated forever.
            long now = System.currentTimeMillis();
            if (this.wrongArenaSince == 0L) {
                this.wrongArenaSince = now;
            } else if (now - this.wrongArenaSince > WRONG_ARENA_GRACE_MILLIS) {
                this.wrongArenaSince = 0L;
                this.cache.abandonHandoff();
                client.getNetworkHandler().getConnection().disconnect(Text.literal(
                        "B4C: this server does not match your match ticket. Queue again from the B4C Lobby."));
            }
            return;
        }
        this.wrongArenaSince = 0L;
        ClientMatchCache.MatchTicket ticket = this.cache.nextTicketToSend();
        if (ticket == null) {
            return;
        }
        this.cache.markInMatch();
        ClientPacketHandler.send(new MatchJoinC2SPacket(
                ticket.matchId(), ticket.mapId(), ticket.team(), ticket.token()));
        LOGGER.info("Sent match ticket {} ({}) to the game server", ticket.matchId(), ticket.mapId());
    }
}
