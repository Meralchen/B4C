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
    /** Match id already handed to the game server, so a reconnect does not resend it. */
    private String sentTicketId;
    /** The arena sent match state, so this client is really seated. */
    public void onSeatConfirmed() {
        this.seatConfirmed = true;
    }

    /**
     * A ticket the arena never accepted used to leave the player standing in the
     * world with no HUD and no way back. If no match state follows the ticket,
     * leave the arena and say why instead of standing there.
     */
    private void checkSeatWatchdog() {
        if (this.sentTicketId == null || this.seatConfirmed) {
            return;
        }
        if (System.currentTimeMillis() - this.ticketSentAt < SEAT_TIMEOUT_MILLIS) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        this.sentTicketId = null;
        this.cache.reset();
        if (client != null && client.getNetworkHandler() != null) {
            client.getNetworkHandler().getConnection().disconnect(Text.literal(
                    "B4C: the arena did not accept your ticket. Queue again from the B4C Lobby."));
        }
    }

    /** The ticket the countdown is connecting with, immune to cache resets. */
    private ClientMatchCache.MatchTicket pendingTicket;
    /** How long the arena has to prove it seated this client before we leave. */
    private static final long SEAT_TIMEOUT_MILLIS = 20_000L;
    private long ticketSentAt;
    private boolean seatConfirmed;

    private ClientMatchmaking() {
    }

    public static ClientMatchmaking get() {
        return INSTANCE;
    }

    public ClientMatchCache cache() {
        return this.cache;
    }

    public boolean isQueueing() {
        return this.socket != null;
    }

    /** The screen a failed match connection falls back to. */
    public Screen returnScreen() {
        return this.returnScreen;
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
        if (client == null || this.socket != null) {
            return;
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
        this.sentTicketId = null;
        this.pendingTicket = null;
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
        // Leaving the lobby server for the match server is a disconnect too, and
        // it arrives right after the countdown released the socket. Resetting
        // here destroyed the very ticket the next server needs; that is why the
        // second player of a match arrived unticketed and never joined.
        if (this.cache.phase() == ClientMatchCache.Phase.CONNECTING_TO_MATCH) {
            return;
        }
        this.cache.reset();
        this.sentTicketId = null;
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
        this.pendingTicket = ticket;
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
        if (client == null || client.player != null || this.sentTicketId != null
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
    private void sendTicketIfConnected() {
        MinecraftClient client = MinecraftClient.getInstance();
        // The countdown keeps its own copy: a socket or lobby disconnect between
        // the dealt ticket and the arena used to empty the cache, and the client
        // then joined the right server with no ticket at all.
        ClientMatchCache.MatchTicket ticket = this.pendingTicket != null
                ? this.pendingTicket : this.cache.ticket();
        if (client == null || ticket == null || client.player == null || client.getNetworkHandler() == null) {
            return;
        }
        if (ticket.matchId().equals(this.sentTicketId)) {
            return;
        }
        this.sentTicketId = ticket.matchId();
        this.pendingTicket = null;
        this.ticketSentAt = System.currentTimeMillis();
        this.seatConfirmed = false;
        this.cache.markInMatch();
        ClientPacketHandler.send(new MatchJoinC2SPacket(
                ticket.matchId(), ticket.mapId(), ticket.team(), ticket.token()));
        LOGGER.info("Sent match ticket {} ({}) to the game server", ticket.matchId(), ticket.mapId());
    }
}
