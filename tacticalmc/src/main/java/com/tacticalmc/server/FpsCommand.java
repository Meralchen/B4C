package com.tacticalmc.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tacticalmc.arena.ArenaRegistry;
import com.tacticalmc.match.Team;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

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
