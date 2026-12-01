package com.tacticalmc.ui.loading;

import com.tacticalmc.matchmaking.ClientMatchCache;
import com.tacticalmc.matchmaking.ClientMatchmaking;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Owns the loading screen and the state it draws. The mixins call it: a
 * matchmade {@code ConnectScreen.connect} seeds it from the match ticket, the
 * terrain screen drives its progress, and closing that screen ends it.
 */
@Environment(EnvType.CLIENT)
public final class LoadingScreenController {
    /** Shown on the loading screen beside the side. */
    public static final String MODE = "HOSTAGE RESCUE";

    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-loading");
    private static final LoadingScreenController INSTANCE = new LoadingScreenController();

    private final LoadingScreenState state = new LoadingScreenState();
    private TacticalLoadingScreen screen;
    private String consumedMatchId;

    private LoadingScreenController() {
    }

    public static LoadingScreenController get() {
        return INSTANCE;
    }

    public LoadingScreenState state() {
        return this.state;
    }

    /** True while a match join is in flight and worth drawing over. */
    public boolean isActive() {
        if (this.state.expired()) {
            LOGGER.warn("Match join to {} did not finish in time; hiding the loading screen", this.state.address());
            this.state.reset();
            return false;
        }
        return this.state.isActive();
    }

    /**
     * Seeds the loading screen from the ticket the countdown screen left in the
     * matchmaking cache. Called for every {@code ConnectScreen.connect}; only a
     * fresh matchmade join (new match id, phase {@code CONNECTING_TO_MATCH})
     * starts a sequence, so an ordinary server join never shows it.
     */
    public void beginMatchJoin() {
        ClientMatchCache cache = ClientMatchmaking.get().cache();
        ClientMatchCache.MatchTicket ticket = cache.ticket();
        if (ticket == null || cache.phase() != ClientMatchCache.Phase.CONNECTING_TO_MATCH) {
            return;
        }
        if (ticket.matchId().equals(this.consumedMatchId)) {
            return;
        }
        this.consumedMatchId = ticket.matchId();
        this.state.begin(ticket.mapId(), ticket.team(), MODE, ticket.addressLabel(), ticket.players().size());
        LOGGER.info("Loading match {} on {} as {}", ticket.matchId(), ticket.mapId(), ticket.team());
    }

    /** Switches to the world-loading phase and reads the chunk counters. */
    public void enterLoadingPhase(MinecraftClient client) {
        if (!isActive()) {
            return;
        }
        this.state.enterLoading();
        if (client == null || client.worldRenderer == null) {
            return;
        }
        double total = client.worldRenderer.getChunkCount();
        if (total <= 0.0D) {
            return;
        }
        this.state.progress((float) (client.worldRenderer.getCompletedChunkCount() / total));
    }

    /** The world is in; the loading screen is done. */
    public void finish() {
        this.state.reset();
        this.screen = null;
    }

    /** Abandons the sequence without touching the matchmaking cache. */
    public void cancel() {
        this.consumedMatchId = null;
        this.state.reset();
        this.screen = null;
    }

    /**
     * Draws the loading screen over the vanilla one.
     *
     * @return true when something was drawn, so the caller cancels the vanilla
     *         render
     */
    public boolean render(DrawContext context, int width, int height, float delta) {
        if (!isActive()) {
            return false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return false;
        }
        if (this.screen == null) {
            this.screen = new TacticalLoadingScreen(this.state);
        }
        if (this.screen.width != width || this.screen.height != height) {
            this.screen.init(client, width, height);
        }
        this.screen.render(context, 0, 0, delta);
        return true;
    }
}
