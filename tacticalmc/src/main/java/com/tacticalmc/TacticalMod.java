package com.tacticalmc;

import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.registry.ModRegistries;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint. Task 02 loads the config and registers the mod's objects;
 * Task 16 extends this class with the packet, tick and combat event wiring.
 */
public class TacticalMod implements ModInitializer {
    public static final String MOD_ID = "tacticalmc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModConfigs.Config config = ModConfigs.get();
        ModRegistries.register();
        LOGGER.info(
                "Tactical MC ready: matchmaking {}:{}, minimum {} players",
                config.matchmakingHost,
                config.matchmakingPort,
                config.minPlayersToStart);
    }
}
