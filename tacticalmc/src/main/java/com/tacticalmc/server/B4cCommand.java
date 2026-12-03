package com.tacticalmc.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaFit;
import com.tacticalmc.arena.ArenaIO;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.arena.ArenaValidator;
import com.tacticalmc.config.ModConfigs;
import com.tacticalmc.content.ContentSource;
import com.tacticalmc.content.MapInstaller;
import com.tacticalmc.content.MapSetup;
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
import java.util.Locale;
import java.util.Optional;

/**
 * The B4C administrable command tree.
 *
 * <p>It keeps the match commands ({@code start}, {@code stop}, {@code maps} and
 * the round test hook) and adds the mandatory map-authoring workflow:
 * classify a world, teleport around it, record the hostage and both team spawns,
 * record the intro camera, set the border and run {@code check}. Only a checked
 * arena can be started with {@code /b4c start}.
 */
public final class B4cCommand {
    private static final int MIN_BORDER = 16;
    private static final int MAX_BORDER = 512;

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("b4c")
                .requires(source -> source.hasPermissionLevel(2))
                .executes(B4cCommand::help)
                .then(CommandManager.literal("help").executes(B4cCommand::help))
                .then(CommandManager.literal("setup")
                        .then(CommandManager.literal("new")
                                .then(CommandManager.literal("map").executes(B4cCommand::setupNewMap))))
                .then(CommandManager.literal("start")
                        .executes(context -> start(context, "chalet"))
                        .then(CommandManager.argument("arena", StringArgumentType.word())
                                .executes(context -> start(context,
                                        StringArgumentType.getString(context, "arena")))))
                .then(CommandManager.literal("stop").executes(B4cCommand::stop))
                .then(CommandManager.literal("maps").executes(B4cCommand::maps))
                .then(CommandManager.literal("map")
                        .then(CommandManager.literal("install")
                                .then(CommandManager.argument("archive", StringArgumentType.greedyString())
                                        .executes(context -> install(context, null)))))
                .then(CommandManager.literal("endround")
                        .then(CommandManager.literal("attackers")
                                .executes(context -> endRound(context, Team.ALPHA)))
                        .then(CommandManager.literal("defenders")
                                .executes(context -> endRound(context, Team.BRAVO))))
                .then(CommandManager.literal("arena")
                        .then(CommandManager.literal("classify")
                                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                                        .executes(B4cCommand::classify)))
                        .then(CommandManager.literal("teleport")
                                .then(CommandManager.argument("arena", StringArgumentType.word())
                                        .executes(B4cCommand::teleport)))
                        .then(spawnNode("setspawn"))
                        .then(CommandManager.literal("set")
                                .then(spawnNode("spawn"))
                                .then(borderNode("worldborder")))
                        .then(CommandManager.literal("intro")
                                .then(CommandManager.literal("pos")
                                        .then(CommandManager.argument("pos", IntegerArgumentType.integer(1, 32))
                                                .executes(B4cCommand::intro))))
                        .then(borderNode("setworldborder"))
                        .then(CommandManager.literal("check")
                                .executes(context -> check(context, null))
                                .then(CommandManager.argument("arena", StringArgumentType.word())
                                        .executes(context -> check(context,
                                                StringArgumentType.getString(context, "arena")))))
                        .then(CommandManager.literal("fit")
                                .then(CommandManager.argument("arena", StringArgumentType.word())
                                        .executes(context -> fit(context,
                                                StringArgumentType.getString(context, "arena"), 8))
                                        .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 32))
                                                .executes(context -> fit(context,
                                                        StringArgumentType.getString(context, "arena"),
                                                        IntegerArgumentType.getInteger(context, "radius"))))))
                        .then(CommandManager.literal("list").executes(B4cCommand::list))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> spawnNode(String name) {
        return CommandManager.literal(name)
                .then(CommandManager.literal("hostage")
                        .executes(context -> setSpawn(context, "hostage")))
                .then(CommandManager.literal("attackers")
                        .executes(context -> setSpawn(context, "attackers")))
                .then(CommandManager.literal("defenders")
                        .executes(context -> setSpawn(context, "defenders")))
                .then(CommandManager.literal("extraction")
                        .executes(context -> setSpawn(context, "extraction")));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> borderNode(String name) {
        return CommandManager.literal(name)
                .executes(context -> setBorder(context, -1))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(MIN_BORDER, MAX_BORDER))
                        .executes(context -> setBorder(context, IntegerArgumentType.getInteger(context, "radius"))));
    }

    /** Everything the command tree offers, one line each. */
    private static int help(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        List<String> lines = List.of(
                "B4C TAXTIXLEMC  //  COMMANDS",
                command("/b4c start [map]", "start a checked arena (default chalet)"),
                command("/b4c stop", "stop the running match"),
                command("/b4c maps", "map inbox, archives and classified arenas"),
                command("/b4c endround attackers|defenders", "end the live round for testing"),
                command("/b4c setup new map", "create the map inbox folder"),
                command("/b4c map install <archive>", "install a map archive from the inbox"),
                command("/b4c arena classify <file> <name>", "classify a world into a new arena"),
                command("/b4c arena teleport <arena>", "teleport to an arena centre"),
                command("/b4c arena setspawn <kind>", "hostage | attackers | defenders | extraction"),
                command("/b4c arena setworldborder [radius]", "set the arena border"),
                command("/b4c arena intro pos <1-32>", "save an intro camera pose"),
                command("/b4c arena check [arena]", "validate arenas and mark them ready"),
                command("/b4c arena fit <arena> [radius]", "snap points onto the nearest real floors"),
                command("/b4c arena list", "list classified arenas"),
                "A round never saves the map: the arena is restored from its snapshot between rounds.");
        for (String line : lines) {
            source.sendFeedback(() -> Text.literal(line), false);
        }
        return 1;
    }

    /** One help line with the command padded to a fixed column. */
    private static String command(String command, String description) {
        StringBuilder line = new StringBuilder(command);
        while (line.length() < 44) {
            line.append(' ');
        }
        return line.append(description).toString();
    }

    private static int setupNewMap(CommandContext<ServerCommandSource> context) {
        Path folder = MapSetup.ensureMapsDirectory();
        context.getSource().sendFeedback(() -> Text.literal(
                "B4C map inbox ready: " + folder + ". Put a map .zip or world folder there, then use "
                        + "/b4c arena classify <file-or-folder> <arena-name>."), false);
        return 1;
    }

    private static int classify(CommandContext<ServerCommandSource> context) {
        String raw = StringArgumentType.getString(context, "args").trim();
        int space = raw.lastIndexOf(' ');
        if (space <= 0 || space == raw.length() - 1) {
            context.getSource().sendError(Text.literal(
                    "Usage: /b4c arena classify <map-file-or-folder> <arena-name>"));
            return 0;
        }
        String source = raw.substring(0, space).trim();
        String name = raw.substring(space + 1).trim();
        MapSetup.Result result = MapSetup.classify(source, name);
        if (result.ok()) {
            context.getSource().sendFeedback(() -> Text.literal(result.message()), true);
            return 1;
        }
        context.getSource().sendError(Text.literal(result.message()));
        return 0;
    }

    private static int start(CommandContext<ServerCommandSource> context, String requested) {
        ServerCommandSource source = context.getSource();
        if (MatchService.active() != null) {
            source.sendError(Text.literal("A match is already running."));
            return 0;
        }
        String id = requested.trim().toLowerCase(Locale.ROOT);
        Optional<Arena> checked = ArenaIO.load(id);
        if (checked.isEmpty()) {
            Optional<Arena> draft = ArenaIO.loadEditable(id);
            if (draft.isEmpty()) {
                source.sendError(Text.literal("Arena '" + id
                        + "' is not classified. Run /b4c arena check " + id + " after setting it up."));
            } else {
                source.sendError(Text.literal("Arena '" + id + "' is not playable yet: "
                        + String.join("; ", draft.get().setupIssues())
                        + ". Run /b4c arena check " + id + " when done."));
            }
            return 0;
        }
        Arena arena = checked.get();
        ServerPlayerEntity runner = source.getPlayer();
        if (runner == null) {
            source.sendError(Text.literal("Run this as a player so the match has a starting world."));
            return 0;
        }
        ServerWorld world = (ServerWorld) runner.getWorld();
        String levelName = source.getServer().getSaveProperties().getLevelName();
        if (!arena.name().equalsIgnoreCase(levelName)) {
            source.sendError(Text.literal("Arena '" + id + "' belongs to level '" + arena.name()
                    + "', but this server is running '" + levelName
                    + "'. Set level-name=" + arena.world() + " in server.properties and restart."));
            return 0;
        }
        MatchService service = MatchService.createAuthored(world, arena);
        if (service == null) {
            source.sendError(Text.literal("Could not start the arena."));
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
        source.sendFeedback(() -> Text.literal("Match started on " + arena.name()
                + " (" + id + ") in " + levelName + "."), true);
        return 1;
    }

    private static int stop(CommandContext<ServerCommandSource> context) {
        if (MatchService.active() == null) {
            context.getSource().sendError(Text.literal("No match is running."));
            return 0;
        }
        MatchService.stopActive();
        context.getSource().sendFeedback(() -> Text.literal("Match stopped."), true);
        return 1;
    }

    private static int teleport(CommandContext<ServerCommandSource> context) {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendError(Text.literal("Run this as a player."));
            return 0;
        }
        String id = StringArgumentType.getString(context, "arena").toLowerCase(Locale.ROOT);
        Optional<Arena> loaded = ArenaIO.loadEditable(id);
        if (loaded.isEmpty()) {
            context.getSource().sendError(Text.literal("No arena '" + id + "'. Classify it first."));
            return 0;
        }
        Arena arena = loaded.get();
        String levelName = context.getSource().getServer().getSaveProperties().getLevelName();
        if (!arena.name().equalsIgnoreCase(levelName)) {
            context.getSource().sendError(Text.literal("Arena '" + id + "' is meant for level '"
                    + arena.name() + "'. Set level-name=" + arena.world() + " and restart first."));
            return 0;
        }
        ArenaPoint point = arena.center();
        player.teleport((ServerWorld) player.getWorld(), point.x() + 0.5D, point.y(), point.z() + 0.5D,
                player.getYaw(), player.getPitch());
        context.getSource().sendFeedback(() -> Text.literal("Teleported to arena '" + id
                + "' at " + point.x() + ", " + point.y() + ", " + point.z()
                + ". Set points with /b4c arena setspawn."), false);
        return 1;
    }

    private static int setSpawn(CommandContext<ServerCommandSource> context, String kind) {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendError(Text.literal("Stand at the point and run this as a player."));
            return 0;
        }
        String id = currentArenaId(context);
        Optional<Arena> loaded = ArenaIO.loadEditable(id);
        if (loaded.isEmpty()) {
            context.getSource().sendError(Text.literal("No arena '" + id + "'. Classify it first."));
            return 0;
        }
        Arena arena = loaded.get();
        ArenaPoint point = new ArenaPoint((int) Math.floor(player.getX()),
                (int) Math.floor(player.getY()), (int) Math.floor(player.getZ()));
        switch (kind) {
            case "hostage" -> arena.hostage(point);
            case "extraction" -> arena.extraction(point);
            case "attackers" -> arena.addSpawn(Team.ALPHA, point);
            case "defenders" -> arena.addSpawn(Team.BRAVO, point);
            default -> {
                return 0;
            }
        }
        arena.checked(false);
        boolean saved = ArenaIO.save(arena);
        context.getSource().sendFeedback(() -> Text.literal((saved ? "Saved " : "Could not save ")
                + kind + " point for '" + id + "' at " + point.x() + ", " + point.y() + ", "
                + point.z() + ". Re-run /b4c arena check " + id + " when all points are in."), true);
        return saved ? 1 : 0;
    }

    private static int intro(CommandContext<ServerCommandSource> context) {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendError(Text.literal("Stand at the camera position and run this as a player."));
            return 0;
        }
        int number = IntegerArgumentType.getInteger(context, "pos");
        String id = currentArenaId(context);
        Optional<Arena> loaded = ArenaIO.loadEditable(id);
        if (loaded.isEmpty()) {
            context.getSource().sendError(Text.literal("No arena '" + id + "'. Classify it first."));
            return 0;
        }
        Arena arena = loaded.get();
        arena.setIntro(number - 1, new Arena.IntroPoint(player.getX(), player.getEyeY(), player.getZ(),
                player.getYaw(), player.getPitch()));
        arena.checked(false);
        boolean saved = ArenaIO.save(arena);
        context.getSource().sendFeedback(() -> Text.literal((saved ? "Saved " : "Could not save ")
                + "intro camera " + number + " for '" + id + "'. Capture at least two positions."), true);
        return saved ? 1 : 0;
    }

    private static int setBorder(CommandContext<ServerCommandSource> context, int radius) {
        String id = currentArenaId(context);
        Optional<Arena> loaded = ArenaIO.loadEditable(id);
        if (loaded.isEmpty()) {
            context.getSource().sendError(Text.literal("No arena '" + id + "'. Classify it first."));
            return 0;
        }
        Arena arena = loaded.get();
        ServerPlayerEntity player = context.getSource().getPlayer();
        ArenaPoint center = player == null ? arena.center()
                : new ArenaPoint((int) Math.floor(player.getX()), (int) Math.floor(player.getY()),
                        (int) Math.floor(player.getZ()));
        int size = radius > 0 ? radius : 96;
        arena.borderRadius(size).checked(false);
        if (player != null) {
            player.getWorld().getWorldBorder().setCenter(center.x() + 0.5D, center.z() + 0.5D);
            player.getWorld().getWorldBorder().setSize(size * 2.0D);
        }
        boolean saved = ArenaIO.save(arena);
        context.getSource().sendFeedback(() -> Text.literal((saved ? "Saved " : "Could not save ")
                + "a " + size + "-block border around " + center.x() + ", " + center.z()
                + " for '" + id + "'. Re-run /b4c arena check " + id + "."), true);
        return saved ? 1 : 0;
    }

    private static int check(CommandContext<ServerCommandSource> context, String requested) {
        List<String> ids = requested == null ? ArenaIO.listIds()
                : List.of(requested.toLowerCase(Locale.ROOT));
        if (ids.isEmpty()) {
            context.getSource().sendError(Text.literal(
                    "No arenas to check. Classify a map with /b4c arena classify first."));
            return 0;
        }
        int ready = 0;
        for (String id : ids) {
            Optional<Arena> loaded = ArenaIO.loadEditable(id);
            if (loaded.isEmpty()) {
                context.getSource().sendError(Text.literal(id + ": no arena file."));
                continue;
            }
            Arena arena = loaded.get();
            MinecraftServer server = context.getSource().getServer();
            List<String> issues = arena.setupIssues();
            if (issues.isEmpty() && !arena.name().equalsIgnoreCase(
                    server.getSaveProperties().getLevelName())) {
                issues.add("level '" + arena.name()
                        + "' is not loaded; start level-name=" + arena.world()
                        + " to validate it");
            }
            if (issues.isEmpty()) {
                issues.addAll(ArenaValidator.validate(server.getOverworld(), arena));
            }
            arena.checked(issues.isEmpty());
            ArenaIO.save(arena);
            if (issues.isEmpty()) {
                ready++;
                context.getSource().sendFeedback(() -> Text.literal(id + ": READY"), false);
            } else {
                context.getSource().sendError(Text.literal(id + ": NOT READY - "
                        + String.join("; ", issues)));
            }
        }
        int readyCount = ready;
        context.getSource().sendFeedback(() -> Text.literal(
                "Arena check complete: " + readyCount + "/" + ids.size() + " ready."), false);
        return readyCount;
    }

    /**
     * Snaps an arena's points and intro floor to the loaded world and runs the
     * full validator. The operator gets one line per moved point; a point with
     * no standable floor in range stays where it was and is named.
     */
    private static int fit(CommandContext<ServerCommandSource> context, String requested, int radius) {
        String id = requested.trim().toLowerCase(Locale.ROOT);
        MinecraftServer server = context.getSource().getServer();
        Optional<Arena> loaded = ArenaIO.loadEditable(id);
        if (loaded.isEmpty()) {
            context.getSource().sendError(Text.literal("No arena '" + id + "'. Classify it first."));
            return 0;
        }
        Arena arena = loaded.get();
        if (!arena.name().equalsIgnoreCase(server.getSaveProperties().getLevelName())) {
            context.getSource().sendError(Text.literal("Arena '" + id + "' is meant for level '"
                    + arena.name() + "'; start level-name=" + arena.world() + " to fit it."));
            return 0;
        }
        ArenaFit.Report report = ArenaFit.fit(server, arena, radius);
        if (report.moves().isEmpty()) {
            context.getSource().sendFeedback(() -> Text.literal(
                    id + ": every point already stands on a floor"), false);
        } else {
            for (String move : report.moves()) {
                context.getSource().sendFeedback(() -> Text.literal("  " + move), false);
            }
        }
        if (!report.issues().isEmpty()) {
            context.getSource().sendError(Text.literal(id + ": NOT READY - "
                    + String.join("; ", report.issues())));
            return 0;
        }
        context.getSource().sendFeedback(() -> Text.literal(id
                + ": READY - every point fitted and validated on " + arena.name()), true);
        return 1;
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        List<String> ids = ArenaIO.listIds();
        context.getSource().sendFeedback(() -> Text.literal("Arenas (" + ids.size() + "): "
                + (ids.isEmpty() ? "none" : String.join(", ", ids))), false);
        return 1;
    }

    private static String currentArenaId(CommandContext<ServerCommandSource> context) {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            return "";
        }
        // The operator is expected to stand in the arena's world; the nearest
        // classified arena is the one they are authoring.
        String level = context.getSource().getServer().getSaveProperties().getLevelName();
        for (String id : ArenaIO.listIds()) {
            Optional<Arena> arena = ArenaIO.loadEditable(id);
            if (arena.isPresent() && level.equalsIgnoreCase(arena.get().name())) {
                return id;
            }
        }
        return level.toLowerCase(Locale.ROOT);
    }

    private static int maps(CommandContext<ServerCommandSource> context) {
        List<String> archives = MapSync.localArchives(FabricLoader.getInstance().getConfigDir());
        List<String> arenas = ArenaIO.listIds();
        context.getSource().sendFeedback(() -> Text.literal("Map inbox: " + MapSetup.mapsDirectory()), false);
        context.getSource().sendFeedback(() -> Text.literal("Archives (" + archives.size() + "): "
                + (archives.isEmpty() ? "none" : String.join(", ", archives))), false);
        context.getSource().sendFeedback(() -> Text.literal("Arenas (" + arenas.size() + "): "
                + (arenas.isEmpty() ? "none" : String.join(", ", arenas))), false);
        return 1;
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
        }, "b4c-map-install");
        worker.setDaemon(true);
        worker.start();
        return 1;
    }

    private static int endRound(CommandContext<ServerCommandSource> context, Team winner) {
        MatchService service = MatchService.active();
        if (service == null) {
            context.getSource().sendError(Text.literal("No match is running."));
            return 0;
        }
        if (!service.controller().state().endRound(winner, "TEST END")) {
            context.getSource().sendError(Text.literal("The round is not live."));
            return 0;
        }
        context.getSource().sendFeedback(() -> Text.literal("Round ended for " + winner.tag() + "."), true);
        return 1;
    }

    private B4cCommand() {
    }
}
