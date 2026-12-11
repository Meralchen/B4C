package com.tacticalmc;

import com.tacticalmc.arena.ArenaBootCheck;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.content.ContentSource;
import com.tacticalmc.content.MapSync;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import com.tacticalmc.matchmaking.MatchmakingCoordinatorServer;
import com.tacticalmc.network.PacketHandler;
import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.c2s.KillcamRequestC2SPacket;
import com.tacticalmc.network.packet.c2s.MatchJoinC2SPacket;
import com.tacticalmc.network.packet.c2s.PickupHostageC2SPacket;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.c2s.SpawnReadyC2SPacket;
import com.tacticalmc.registry.ModRegistries;
import com.tacticalmc.server.B4cCommand;
import com.tacticalmc.server.MatchService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Main entrypoint: loads the config, registers the mod's objects, then wires the
 * server half of a match — the {@code /b4c} commands, the server tick that
 * advances the round controller, joins and leaves, the damage and death events
 * that feed it, and the four client packets it answers.
 *
 * <p>Everything here is inert until the lobby deals an arena and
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

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            B4cCommand.register(dispatcher);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            MatchService service = MatchService.active();
            if (service != null) {
                service.tick();
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                MatchService.onLeave(handler.player));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(MatchService::allowDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(MatchService::afterDeath);

        registerReceivers();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server.isDedicated()) {
                ArenaBootCheck.run(server);
                startMatchmaking(server);
                syncMapsInBackground(server);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            stopMatchmaking();
            MatchService.onServerStopping();
        });

        LOGGER.info(
                "B4C TaxtixleMC ready: matchmaking {}:{}, minimum {} players",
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
        PacketHandler.registerServerReceiver(MatchJoinC2SPacket.ID,
                (server, player, handler, buf, sender) -> {
                    MatchJoinC2SPacket packet = MatchJoinC2SPacket.read(buf);
                    server.execute(() -> MatchService.onMatchJoin(player, packet));
                });
        PacketHandler.registerServerReceiver(SpawnReadyC2SPacket.ID,
                (server, player, handler, buf, sender) -> server.execute(
                        () -> MatchService.onSpawnReady(player)));
        PacketHandler.registerServerReceiver(PickupHostageC2SPacket.ID,
                (server, player, handler, buf, sender) -> server.execute(
                        () -> com.tacticalmc.match.HostageObjective.tryPickupNearest(player)));
    }

    /** The running coordinator, or null when this is not a dedicated server. */
    public static MatchmakingCoordinatorServer matchmaking() {
        return matchmaking;
    }

    /**
     * Pulls the map content once, off the server thread: a slow or unreachable
     * repository delays nothing, and the procedural arenas still work without it.
     */
    private static void syncMapsInBackground(MinecraftServer server) {
        ModConfigs.Config config = ModConfigs.get();
        ModConfigs.Content content = config.content;
        if (!content.enabled || !content.syncMapsOnStart) {
            return;
        }
        ContentSource archives = MapSync.archiveSource(content.owner, content.repo, content.ref);
        ContentSource arenas = MapSync.arenaSource(content.owner, content.repo, content.ref);
        if (archives == null || arenas == null) {
            return;
        }
        Path configDir = FabricLoader.getInstance().getConfigDir();
        String mapsPath = content.mapsPath;
        Thread worker = new Thread(() -> {
            MapSync.Report report = MapSync.sync(archives, arenas, configDir, mapsPath);
            LOGGER.info("{} ({} map content from {}/{})", MapSync.describe(report),
                    report.total(), content.owner, content.repo);
        }, "tacticalmc-map-sync");
        worker.setDaemon(true);
        worker.start();
    }

    private static void startMatchmaking(MinecraftServer server) {
        if (matchmaking != null && matchmaking.isRunning()) {
            return;
        }
        // Publish every map this boot validated, even on a per-map server that
        // does not run the coordinator, so the lobby can advertise it.
        java.util.List<String> validated = playableMaps(server);
        for (String id : validated) {
            com.tacticalmc.matchmaking.ReadyMaps.mark(id);
        }
        if (!com.tacticalmc.matchmaking.GamePorts.matchmakingEnabled()) {
            if (ModConfigs.get().matchmakingSecret.isBlank()) {
                LOGGER.warn("No matchmakingSecret is set; this per-map server cannot accept the "
                        + "lobby's signed tickets. start-all.sh writes a shared secret.");
            }
            LOGGER.info("Matchmaking coordinator disabled on this server; it hosts a subserver map");
            return;
        }
        try {
            // A multi-map deployment declares one game server port per map; the
            // coordinator hands each match to the server that loaded that level.
            // Without the list this is a single-map server and only its loaded,
            // checked arena may be advertised.
            var ports = com.tacticalmc.matchmaking.GamePorts.load();
            var settings = MatchmakingCoordinatorServer.Settings.from(ModConfigs.get())
                    .withGamePorts(ports)
                    .withPlayableMaps(ports.isEmpty()
                            ? validated
                            : java.util.List.copyOf(ports.keySet()));
            matchmaking = new MatchmakingCoordinatorServer(settings);
            matchmaking.start();
        } catch (RuntimeException e) {
            LOGGER.error("Could not start the matchmaking coordinator on port {}",
                    ModConfigs.get().matchmakingPort, e);
            matchmaking = null;
        }
    }

    /**
     * The maps this level can play alone: an authored arena that this boot
     * validated (checked, no setup issues) and whose display name is this level.
     * An unchecked arena is never advertised just because its file exists; a map
     * in another world needs its own game server declared in {@code b4c.gamePorts}.
     */
    private static java.util.List<String> playableMaps(MinecraftServer server) {
        String level = server.getSaveProperties().getLevelName();
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String id : com.tacticalmc.arena.ArenaRegistry.rotation()) {
            java.util.Optional<com.tacticalmc.arena.Arena> arena =
                    com.tacticalmc.arena.ArenaIO.loadEditable(id);
            if (arena.isPresent() && arena.get().checked()
                    && arena.get().setupIssues().isEmpty()
                    && arena.get().name().equalsIgnoreCase(level)) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static void stopMatchmaking() {
        if (matchmaking != null) {
            matchmaking.stop();
            matchmaking = null;
        }
    }
}
