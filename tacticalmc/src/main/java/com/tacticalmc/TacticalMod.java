package com.tacticalmc;

import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.matchmaking.MatchmakingCoordinatorServer;
import com.tacticalmc.network.PacketHandler;
import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.c2s.KillcamRequestC2SPacket;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.registry.ModRegistries;
import com.tacticalmc.server.FpsCommand;
import com.tacticalmc.server.MatchService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint: loads the config, registers the mod's objects, then wires the
 * server half of a match — the {@code /fps} commands, the server tick that
 * advances the round controller, joins and leaves, the damage and death events
 * that feed it, and the four client packets it answers.
 *
 * <p>Everything here is inert until {@code /fps start} builds an arena and
 * creates a {@link MatchService}: a damage event or a packet with no match
 * running changes nothing. Stopping the server stops the match and the
 * matchmaking coordinator together.
 */
public class TacticalMod implements ModInitializer {
    public static final String MOD_ID = "tacticalmc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static MatchmakingCoordinatorServer matchmaking;

    @Override
    public void onInitialize() {
        ModConfigs.Config config = ModConfigs.get();
        ModRegistries.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                FpsCommand.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            MatchService service = MatchService.active();
            if (service != null) {
                service.tick();
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                MatchService.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                MatchService.onLeave(handler.player));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(MatchService::allowDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(MatchService::afterDeath);

        registerReceivers();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server.isDedicated()) {
                startMatchmaking();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            stopMatchmaking();
            MatchService.onServerStopping();
        });

        LOGGER.info(
                "Tactical MC ready: matchmaking {}:{}, minimum {} players",
                config.matchmakingHost,
                config.matchmakingPort,
                config.minPlayersToStart);
    }

    /** C2S receivers: read on the network thread, apply on the server thread. */
    private static void registerReceivers() {
        PacketHandler.registerServerReceiver(SelectLoadoutC2SPacket.ID,
                (server, player, handler, buf, sender) -> {
                    SelectLoadoutC2SPacket packet = SelectLoadoutC2SPacket.read(buf);
                    server.execute(() -> MatchService.onSelectLoadout(player, packet));
                });
        PacketHandler.registerServerReceiver(ReadyC2SPacket.ID,
                (server, player, handler, buf, sender) -> {
                    ReadyC2SPacket packet = ReadyC2SPacket.read(buf);
                    server.execute(() -> MatchService.onReady(player, packet));
                });
        PacketHandler.registerServerReceiver(KillcamRequestC2SPacket.ID,
                (server, player, handler, buf, sender) -> {
                    KillcamRequestC2SPacket packet = KillcamRequestC2SPacket.read(buf);
                    server.execute(() -> MatchService.onKillcamRequest(player, packet));
                });
        PacketHandler.registerServerReceiver(DroneControlC2SPacket.ID,
                (server, player, handler, buf, sender) -> {
                    DroneControlC2SPacket packet = DroneControlC2SPacket.read(buf);
                    server.execute(() -> MatchService.onDroneControl(player, packet));
                });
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
