package com.tacticalmc.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tacticalmc.arena.ArenaIO;
import com.tacticalmc.arena.ArenaRegistry;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.content.ContentSource;
import com.tacticalmc.content.MapInstaller;
import com.tacticalmc.content.MapSync;
import com.tacticalmc.match.Team;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Path;
import java.util.List;

/**
 * The server's {@code /fps} command tree, as the spec's runbook describes it:
 *
 * <ul>
 *   <li>{@code /fps start [map]} builds the arena twelve blocks east of the
 *       runner, on their own level, joins everyone online and starts a match.</li>
 *   <li>{@code /fps stop} ends the match and returns to the queue.</li>
 *   <li>{@code /fps arena} rebuilds the running arena in place.</li>
 *   <li>{@code /fps endround <attackers|defenders>} is the documented test hook
 *       that force-finishes the live round.</li>
 * </ul>
 */
public final class FpsCommand {
    /** Arena anchor distance from the runner, from the spec. */
    public static final int ARENA_OFFSET_X = 12;

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("fps")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.literal("start")
                        .executes(context -> start(context, ArenaRegistry.DEFAULT_MAP_ID))
                        .then(CommandManager.argument("map", StringArgumentType.word())
                                .executes(context -> start(context,
                                        StringArgumentType.getString(context, "map")))))
                .then(CommandManager.literal("stop").executes(FpsCommand::stop))
                .then(CommandManager.literal("arena").executes(FpsCommand::arena))
                .then(CommandManager.literal("maps")
                        .executes(FpsCommand::maps)
                        .then(CommandManager.literal("sync").executes(FpsCommand::syncMaps)))
                .then(CommandManager.literal("map")
                        .then(CommandManager.literal("install")
                                .then(CommandManager.argument("archive", StringArgumentType.greedyString())
                                        .executes(FpsCommand::installMap))
                                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                                        .then(CommandManager.argument("archive",
                                                                        StringArgumentType.greedyString())
                                                                .executes(FpsCommand::installMapAt)))))))
                .then(CommandManager.literal("endround")
                        .then(CommandManager.literal("attackers")
                                .executes(context -> endRound(context, Team.ALPHA)))
                        .then(CommandManager.literal("defenders")
                                .executes(context -> endRound(context, Team.BRAVO)))));
    }

    private static int start(CommandContext<ServerCommandSource> context, String mapId) {
        ServerCommandSource source = context.getSource();
        if (MatchService.active() != null) {
            source.sendError(Text.literal("A match is already running."));
            return 0;
        }
        ServerPlayerEntity runner = source.getPlayer();
        if (runner == null) {
            source.sendError(Text.literal("Run this as a player so the arena has an anchor."));
            return 0;
        }
        ServerWorld world = (ServerWorld) runner.getWorld();
        BlockPos origin = new BlockPos(runner.getBlockX() + ARENA_OFFSET_X, runner.getBlockY(),
                runner.getBlockZ());
        MatchService service = MatchService.create(world, origin, mapId);
        if (service == null) {
            source.sendError(Text.literal("Could not build the arena here."));
            return 0;
        }
        for (ServerPlayerEntity online : source.getServer().getPlayerManager().getPlayerList()) {
            service.join(online);
        }
        String matchId = "match-" + world.getTime();
        if (!service.start(matchId)) {
            service.stop();
            source.sendError(Text.literal("Could not start the match."));
            return 0;
        }
        source.sendFeedback(() -> Text.literal("Match started on "
                + ArenaRegistry.displayName(mapId) + " at " + origin.toShortString()), true);
        return 1;
    }

    /** Lists the map archives the content sync has already put on disk. */
    private static int maps(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        List<String> archives = MapSync.localArchives(FabricLoader.getInstance().getConfigDir());
        List<String> arenas = ArenaIO.listIds();
        if (archives.isEmpty() && arenas.isEmpty()) {
            source.sendFeedback(() -> Text.literal("No synced maps yet; run /fps maps sync."), false);
            return 1;
        }
        source.sendFeedback(() -> Text.literal("Map archives (" + archives.size() + "): "
                + (archives.isEmpty() ? "none" : String.join(", ", archives))), false);
        source.sendFeedback(() -> Text.literal("Arenas (" + arenas.size() + "): "
                + (arenas.isEmpty() ? "none" : String.join(", ", arenas))), false);
        return 1;
    }

    /**
     * Installs a synced map archive as a world plus an arena, off the server
     * thread, and reports where it landed and how to play it.
     */
    private static int installMap(CommandContext<ServerCommandSource> context) {
        return install(context, null);
    }

    /** Install with operator-supplied coordinates, for a world that has no spawn. */
    private static int installMapAt(CommandContext<ServerCommandSource> context) {
        return install(context, new MapInstaller.Spawn(
                IntegerArgumentType.getInteger(context, "x"),
                IntegerArgumentType.getInteger(context, "y"),
                IntegerArgumentType.getInteger(context, "z")));
    }

    private static int install(CommandContext<ServerCommandSource> context, MapInstaller.Spawn spawn) {
        ServerCommandSource source = context.getSource();
        String archive = StringArgumentType.getString(context, "archive");
        MinecraftServer server = source.getServer();
        Path configDir = FabricLoader.getInstance().getConfigDir();
        Path runDirectory = FabricLoader.getInstance().getGameDir();
        source.sendFeedback(() -> Text.literal("Installing map '" + archive + "'..."), false);
        Thread worker = new Thread(() -> {
            MapInstaller.Result result = MapInstaller.install(configDir, runDirectory, archive, spawn);
            server.execute(() -> {
                if (result.ok()) {
                    source.sendFeedback(() -> Text.literal(result.message()), true);
                } else {
                    source.sendError(Text.literal(result.message()));
                }
            });
        }, "tacticalmc-map-install");
        worker.setDaemon(true);
        worker.start();
        return 1;
    }

    /** Re-runs the GitHub map sync in the background and reports when it lands. */
    private static int syncMaps(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ModConfigs.Content content = ModConfigs.get().content;
        if (!content.enabled) {
            source.sendError(Text.literal("Content sync is disabled in config/tacticalmc.json."));
            return 0;
        }
        ContentSource archives = MapSync.archiveSource(content.owner, content.repo, content.ref);
        ContentSource arenas = MapSync.arenaSource(content.owner, content.repo, content.ref);
        if (archives == null || arenas == null) {
            source.sendError(Text.literal("Set content.owner and content.repo in config/tacticalmc.json."));
            return 0;
        }
        MinecraftServer server = source.getServer();
        Path configDir = FabricLoader.getInstance().getConfigDir();
        source.sendFeedback(() -> Text.literal("Syncing maps from " + content.owner + "/"
                + content.repo + "@" + content.ref + "..."), false);
        Thread worker = new Thread(() -> {
            MapSync.Report report = MapSync.sync(archives, arenas, configDir, content.mapsPath);
            String message = MapSync.describe(report);
            server.execute(() -> source.sendFeedback(() -> Text.literal(message), false));
        }, "tacticalmc-map-sync");
        worker.setDaemon(true);
        worker.start();
        return 1;
    }

    private static int stop(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        if (MatchService.active() == null) {
            source.sendError(Text.literal("No match is running."));
            return 0;
        }
        MatchService.stopActive();
        source.sendFeedback(() -> Text.literal("Match stopped."), true);
        return 1;
    }

    private static int arena(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        MatchService service = MatchService.active();
        if (service == null) {
            source.sendError(Text.literal("No match is running."));
            return 0;
        }
        service.instance().reset();
        source.sendFeedback(() -> Text.literal("Arena "
                + service.instance().arena().name() + " rebuilt."), true);
        return 1;
    }

    private static int endRound(CommandContext<ServerCommandSource> context, Team winner) {
        ServerCommandSource source = context.getSource();
        MatchService service = MatchService.active();
        if (service == null) {
            source.sendError(Text.literal("No match is running."));
            return 0;
        }
        if (!service.controller().state().endRound(winner, "TEST END")) {
            source.sendError(Text.literal("The round is not live."));
            return 0;
        }
        source.sendFeedback(() -> Text.literal("Round ended for " + winner.tag() + "."), true);
        return 1;
    }

    private FpsCommand() {
    }
}
