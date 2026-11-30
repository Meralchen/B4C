package com.fpscraft.command;

import com.fpscraft.game.Arena;
import com.fpscraft.game.ArenaIO;
import com.fpscraft.game.GameClass;
import com.fpscraft.game.GameManager;
import com.fpscraft.game.MatchState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** /fps - the whole operator surface. */
public final class FpsCommand {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("fps")
                .then(CommandManager.literal("start")
                        .executes(ctx -> start(ctx, 12))
                        .then(CommandManager.argument("seats", IntegerArgumentType.integer(2, 12))
                                .executes(ctx -> start(ctx, IntegerArgumentType.getInteger(ctx, "seats")))))
                .then(CommandManager.literal("solo").executes(ctx -> start(ctx, 12)))
                .then(CommandManager.literal("arena")
                        .requires(FpsCommand::staff)
                        .executes(FpsCommand::rebuildArena)
                        .then(CommandManager.literal("load")
                                .then(CommandManager.argument("name", StringArgumentType.word())
                                        .executes(FpsCommand::loadArena)))
                        .then(CommandManager.literal("sample").executes(FpsCommand::sampleArena)))
                .then(CommandManager.literal("endround")
                        .requires(FpsCommand::staffOrHost)
                        .then(CommandManager.argument("team", StringArgumentType.word())
                                .executes(ctx -> {
                                    String team = StringArgumentType.getString(ctx, "team").toLowerCase();
                                    GameManager.get().forceRoundEnd("bravo".equals(team) ? com.fpscraft.game.Team.BRAVO
                                            : com.fpscraft.game.Team.ALPHA);
                                    ctx.getSource().sendFeedback(() -> Text.literal("Round ended for " + team), true);
                                    return 1;
                                })))
                .then(CommandManager.literal("stop").requires(FpsCommand::staff).executes(ctx -> {
                    GameManager.get().stop();
                    ctx.getSource().sendFeedback(() -> Text.literal("Match stopped; everyone is back in queue."), true);
                    return 1;
                }))
                .then(CommandManager.literal("join").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    GameManager.get().onJoin(p);
                    ctx.getSource().sendFeedback(() -> Text.literal("Queued."), false);
                    return 1;
                }))
                .then(CommandManager.literal("class")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                    String id = StringArgumentType.getString(ctx, "id");
                                    GameManager.get().setLastClass(p, id);
                                    return 1;
                                })))
                .then(CommandManager.literal("status").executes(ctx -> {
                    GameManager gm = GameManager.get();
                    ctx.getSource().sendFeedback(() -> Text.literal("state=" + gm.state() + " round=" + gm.roundNumber()
                            + " players=" + gm.playerCount() + " elapsed=" + gm.phaseTicks()), false);
                    return 1;
                }))
                .then(CommandManager.literal("help").executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> Text.literal(
                            "/fps start [seats] - build arena 12 blocks away and start\n" +
                            "/fps solo - fill every empty seat with a bot and start\n" +
                            "/fps arena - rebuild the procedural chalet\n" +
                            "/fps arena load <name> - import your authored arena\n" +
                            "/fps arena sample - write an example arena json\n" +
                            "/fps stop - end the match\n" +
                            "/fps class <assault|recon|assassin|sniper|heavy>"), false);
                    return 1;
                })));
    }

    private static boolean staff(ServerCommandSource source) {
        return source.hasPermissionLevel(2);
    }

    /** Ops, or the player who started the current match (the capture harness). */
    private static boolean staffOrHost(ServerCommandSource source) {
        if (source.hasPermissionLevel(2)) return true;
        try {
            return GameManager.get().isHost(source.getPlayerOrThrow());
        } catch (Exception e) {
            return false;
        }
    }

    private static int start(CommandContext<ServerCommandSource> ctx, int seats) {
        ServerPlayerEntity player;
        try {
            player = ctx.getSource().getPlayerOrThrow();
        } catch (Exception e) {
            ctx.getSource().sendError(Text.literal("/fps start must be run by a player (the arena is built 12 blocks from you)."));
            return 0;
        }
        GameManager gm = GameManager.get();
        if (gm.state() != MatchState.QUEUE && gm.state() != MatchState.CELEBRATION) {
            ctx.getSource().sendError(Text.literal("A match is already running. Use /fps stop first."));
            return 0;
        }
        gm.startMatch(player, seats);
        ctx.getSource().sendFeedback(() -> Text.literal("Starting " + seats + " seat match."), true);
        return 1;
    }

    private static int rebuildArena(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        Arena arena = GameManager.get().rebuildArena(p);
        ctx.getSource().sendFeedback(() -> Text.literal("Arena rebuilt at " + arena.center.toShortString()), true);
        return 1;
    }

    private static int loadArena(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "name");
        try {
            Arena arena = ArenaIO.load(ctx.getSource().getServer(), name);
            GameManager.get().loadArena(arena);
            ctx.getSource().sendFeedback(() -> Text.literal("Loaded arena " + arena.name + " (" + arena.alphaSpawns.size()
                    + " alpha / " + arena.bravoSpawns.size() + " bravo spawns)"), true);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(Text.literal("Arena load failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int sampleArena(CommandContext<ServerCommandSource> ctx) {
        try {
            ArenaIO.saveSample(ctx.getSource().getServer());
            ctx.getSource().sendFeedback(() -> Text.literal("Wrote config/fpscraft/arenas/sample.json"), true);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(Text.literal("Could not write sample: " + e.getMessage()));
            return 0;
        }
    }

    private FpsCommand() {
    }
}
