package com.tacticalmc;

import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.matchmaking.MatchmakingCoordinatorServer;
import com.tacticalmc.registry.ModRegistries;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint. Task 02 loads the config and registers the mod's objects;
 * Task 16 extends this class with the packet, tick and combat event wiring.
 */
public class TacticalMod implements ModInitializer {
    public static final String MOD_ID = "tacticalmc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static MatchmakingCoordinatorServer matchmaking;

    @Override
    public void onInitialize() {
        ModConfigs.Config config = ModConfigs.get();
        ModRegistries.register();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server.isDedicated()) {
                startMatchmaking();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopMatchmaking());
        LOGGER.info(
                "Tactical MC ready: matchmaking {}:{}, minimum {} players",
                config.matchmakingHost,
                config.matchmakingPort,
                config.minPlayersToStart);
    }

    /** The running coordinator, or null when this is not a dedicated server. */
    public static MatchmakingCoordinatorServer matchmaking() {
        return matchmaking;
    }

    private static void startMatchmaking() {
        if (matchmaking != null && matchmaking.isRunning()) {
            return;
        }
        try {
            matchmaking = new MatchmakingCoordinatorServer(
                    MatchmakingCoordinatorServer.Settings.from(ModConfigs.get()));
            matchmaking.start();
        } catch (RuntimeException e) {
            LOGGER.error("Could not start the matchmaking coordinator on port {}",
                    ModConfigs.get().matchmakingPort, e);
            matchmaking = null;
        }
    }

    private static void stopMatchmaking() {
        if (matchmaking != null) {
            matchmaking.stop();
            matchmaking = null;
        }
    }
}
