package com.tacticalmc.server;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaIO;
import com.tacticalmc.arena.ArenaInstance;
import com.tacticalmc.arena.ArenaRegistry;
import com.tacticalmc.killcam.KillcamBuffer;
import com.tacticalmc.killstreak.Killstreak;
import com.tacticalmc.loadout.CgmBridge;
import com.tacticalmc.loadout.GameClass;
import com.tacticalmc.loadout.LoadoutService;
import com.tacticalmc.loadout.LoadoutStore;
import com.tacticalmc.match.MatchPhase;
import com.tacticalmc.match.MatchStartGate;
import com.tacticalmc.match.MatchState;
import com.tacticalmc.match.RoundController;
import com.tacticalmc.match.Team;
import com.tacticalmc.matchmaking.MatchmakingCoordinatorServer;
import com.tacticalmc.matchmaking.TicketSigner;
import com.tacticalmc.network.IntroPacketBuilder;
import com.tacticalmc.network.PacketHandler;
import com.tacticalmc.network.S2CPacket;
import com.tacticalmc.network.packet.s2c.CloseLoadoutS2CPacket;
import com.tacticalmc.network.packet.s2c.HitmarkerS2CPacket;
import com.tacticalmc.network.packet.s2c.IntroS2CPacket;
import com.tacticalmc.network.packet.s2c.KillfeedS2CPacket;
import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.c2s.KillcamRequestC2SPacket;
import com.tacticalmc.network.packet.c2s.MatchJoinC2SPacket;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The server side of a running match: it owns the {@link RoundController},
 * forwards the game's events to it (joins, leaves, hits and deaths), answers the
 * four client packets and pushes the match state out to the players.
 *
 * <p>The static handlers are what the entrypoint registers; they do nothing when
 * no match is running, so a player sitting in the lobby is never touched by a
 * damage event. Damage only reaches the controller when it came from something
 * other than the shooter's own body — a CGM projectile — which keeps this from
 * gating explosions, falls or the airstrike the killstreak manager has already
 * filtered by side.
 *
 * <p>Packets are sent only to players with a connection; a headless test player
 * is skipped rather than throwing inside the tick loop.
 */
public final class MatchService {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-match");

    /** Ticks between world-marker updates (twice a second, as the HUD needs). */
    public static final int WAYPOINT_INTERVAL = 10;

    private static MatchService active;

    /** The running match, or null between matches. */
    public static MatchService active() {
        return active;
    }

    /** Builds the procedural arena and starts a match service on it, or null when one is running. */
    public static MatchService create(ServerWorld world, BlockPos origin, String mapId) {
        if (world == null || origin == null || active != null) {
            return null;
        }
        ArenaInstance instance = ArenaInstance.build(world, origin, ArenaRegistry.normalize(mapId));
        MatchService service = new MatchService(world, instance);
        active = service;
        return service;
    }

    /** Starts a match on a checked, authored arena already present in {@code world}. */
    public static MatchService createAuthored(ServerWorld world, com.tacticalmc.arena.Arena arena) {
        if (world == null || arena == null || active != null) {
            return null;
        }
        ArenaInstance instance = ArenaInstance.authored(world, arena);
        MatchService service = new MatchService(world, instance);
        active = service;
        return service;
    }

    /** Stops the running match, if any. */
    public static void stopActive() {
        MatchService service = active;
        if (service != null) {
            service.stop();
        }
    }

    /** Frees the match when the server shuts down. */
    public static void onServerStopping() {
        stopActive();
    }

    public static void onLeave(ServerPlayerEntity player) {
        MatchService service = active;
        if (service != null) {
            service.leave(player);
        }
    }

    /**
     * Damage gate for the entity events.
     *
     * @return false to cancel damage the match refuses (friendly fire, dead players)
     */
    public static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
        MatchService service = active;
        if (service == null || !(victim instanceof ServerPlayerEntity target)) {
            return true;
        }
        if (!(source.getAttacker() instanceof ServerPlayerEntity shooter)) {
            return true;
        }
        Entity direct = source.getSource();
        if (direct == null || direct == shooter) {
            return true;
        }
        if (!CgmBridge.isGun(shooter.getMainHandStack())) {
            return true;
        }
        boolean headshot = direct.getY() > target.getY() + target.getHeight() * 0.72D;
        String weapon = Registries.ITEM.getId(shooter.getMainHandStack().getItem()).toString();
        double distance = shooter.getPos().distanceTo(target.getPos());
        return service.hit(shooter, target, amount, headshot, weapon, distance);
    }

    /** Sends a death to the match so the kill feed, killcam and score see it. */
    public static void afterDeath(LivingEntity entity, DamageSource source) {
        MatchService service = active;
        if (service == null) {
            return;
        }
        if (entity instanceof com.tacticalmc.entity.BotEntity bot) {
            service.controller.onBotDeath(bot);
            return;
        }
        if (!(entity instanceof ServerPlayerEntity victim)) {
            return;
        }
        ServerPlayerEntity killer = source.getAttacker() instanceof ServerPlayerEntity player ? player : null;
        String weapon = killer == null ? ""
                : Registries.ITEM.getId(killer.getMainHandStack().getItem()).toString();
        // A mob has no player entity, but it has a name; the killcam shows it.
        String killerName = killer != null ? killer.getName().getString()
                : source.getSource() != null ? source.getSource().getName().getString() : "";
        LOGGER.info("{} is down at {} ({}, killer={})", victim.getName().getString(),
                victim.getBlockPos().toShortString(), source.getName(), killerName);
        service.death(victim, killer, weapon, killerName);
    }

    public static void onSelectLoadout(ServerPlayerEntity player, SelectLoadoutC2SPacket packet) {
        MatchService service = active;
        if (service != null) {
            service.selectLoadout(player, packet);
        }
    }

    public static void onReady(ServerPlayerEntity player, ReadyC2SPacket packet) {
        MatchService service = active;
        if (service != null) {
            service.ready(player, packet.ready());
        }
    }

    public static void onDroneControl(ServerPlayerEntity player, DroneControlC2SPacket packet) {
        MatchService service = active;
        if (service != null) {
            service.droneControl(player, packet);
        }
    }

    public static void onSpawnReady(ServerPlayerEntity player) {
        MatchService service = active;
        if (service != null) {
            service.controller.onSpawnReady(player);
        }
    }

    public static void onKillcamRequest(ServerPlayerEntity player, KillcamRequestC2SPacket packet) {
        MatchService service = active;
        if (service != null) {
            service.killcamRequest(player, packet.round());
        }
    }

    /**
     * A client that came from the matchmaking countdown tells the game server
     * which match it was dealt. The first ticket holder starts that match on the
     * arena the ticket names; everyone else who arrives with the same ticket
     * joins it. Without this handshake the server never learned what the queue
     * had decided, so a queued player just stood in the lobby while the ticket
     * expired.
     */
    public static void onMatchJoin(ServerPlayerEntity player, MatchJoinC2SPacket packet) {
        if (player == null || packet == null) {
            return;
        }
        // Defence in depth: the lobby refuses a banned player's queue join, so
        // no ticket is issued; this catches a direct connect with an old ticket.
        if (com.tacticalmc.admin.AdminState.shared().isBanned(player.getUuid(),
                player.getGameProfile().getName())) {
            player.networkHandler.disconnect(Text.literal("B4C: you are banned from this server."));
            return;
        }
        MatchService running = active;
        if (running != null) {
            // A ticket for this match, and only a ticket: knowing a match id from
            // somewhere else must not be enough to walk into a live round.
            if (packet.matchId().equals(running.matchId) && consumeTicket(player, packet)) {
                running.seat(player, signedTicket(player, packet));
                // The first arrival waits here; the second arrival is what makes
                // the briefing start. A missing side can never start or cancel
                // a session while its signed ticket is still unseated.
                running.startWhenReady();
            } else {
                player.sendMessage(Text.literal(packet.matchId().equals(running.matchId)
                        ? "B4C: that match ticket has expired. Reconnecting..."
                        : "B4C: this server is already playing another match."), false);
            }
            return;
        }
        if (!validateTicket(player, packet)) {
            player.sendMessage(Text.literal("B4C: that match ticket has expired. Queue again."), false);
            return;
        }
        String mapId = ArenaRegistry.normalize(packet.mapId());
        ServerWorld world = (ServerWorld) player.getWorld();
        String levelName = player.getServer() == null
                ? ""
                : player.getServer().getSaveProperties().getLevelName();
        Optional<Arena> authored = ArenaIO.load(mapId);
        MatchService created;
        if (authored.isPresent() && !authored.get().world().isBlank()
                && !sameWorld(authored.get(), levelName)) {
            // The map is authored for a different world: this server cannot host
            // it, and saying so is better than starting the wrong map.
            player.sendMessage(Text.literal("B4C: " + ArenaRegistry.displayName(mapId)
                    + " runs on its own server (level-name=" + authored.get().world()
                    + "). This one hosts '" + levelName + "'."), false);
            return;
        }
        created = authored.map(arena -> createAuthored(world, arena))
                .orElseGet(() -> create(world, player.getBlockPos(), mapId));
        if (created == null) {
            player.sendMessage(Text.literal("B4C: could not build "
                    + ArenaRegistry.displayName(mapId) + " here."), false);
            return;
        }
        created.awaitMatch(packet.matchId());
        created.seat(player, signedTicket(player, packet));
        consumeTicket(player, packet);
        if (!created.startWhenReady()) {
            LOGGER.info("Match {} is waiting for the other signed side before starting",
                    packet.matchId());
        } else {
            LOGGER.info("Match {} started from a queue ticket on {} for {}",
                    packet.matchId(), mapId, player.getGameProfile().getName());
        }
    }

    /**
     * Accepts a ticket when this process runs the lobby, or when the ticket
     * carries a signature the lobby made with the shared secret. A per-map
     * server started with {@code -Db4c.matchmaking=false} has no coordinator
     * object of its own, so without this it rejected every handed-off ticket.
     */
    private static boolean validateTicket(ServerPlayerEntity player, MatchJoinC2SPacket packet) {
        if (signedTicket(player, packet) == null) {
            return false;
        }
        MatchmakingCoordinatorServer coordinator = TacticalMod.matchmaking();
        return coordinator == null || coordinator.validateTicket(packet.token());
    }

    private static boolean consumeTicket(ServerPlayerEntity player, MatchJoinC2SPacket packet) {
        if (signedTicket(player, packet) == null) {
            return false;
        }
        // A handed-off ticket may be presented once per match server process.
        // The coordinator's store only covers servers that run one.
        if (!CLAIMED_TICKETS.add(packet.token())) {
            return false;
        }
        MatchmakingCoordinatorServer coordinator = TacticalMod.matchmaking();
        return coordinator == null || coordinator.consumeTicket(packet.token());
    }

    /** Tokens already turned into a seat on this server process. */
    private static final java.util.Set<String> CLAIMED_TICKETS =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    /**
     * The one key every ticket is signed and checked with: the config value the
     * coordinator persists. There is no second store to fall back to, so a
     * server cannot accept with one key what the lobby signed with another.
     */
    private static String ticketSecret() {
        return com.tacticalmc.config.ModConfigs.get().matchmakingSecret;
    }

    /**
     * Whether the authored arena was made for this world, using the identity the
     * boot check marks READY with: the level.dat display name the arena carries
     * ("Frutiger Aero Mall"). The map id slug is accepted too, because a world
     * copied without level.dat metadata still sits in a folder named after it.
     */
    private static boolean sameWorld(Arena arena, String levelName) {
        return levelName != null
                && (levelName.equalsIgnoreCase(arena.name())
                || slug(arena.world()).equals(slug(levelName)));
    }

    private static String slug(String value) {
        return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    /**
     * The verified claims of a lobby ticket, or null when it is not for this
     * player and match. Online mode binds the account UUID; offline mode (the
     * normal way a local two-client test runs) derives a different UUID from the
     * name, so the signed name is the identity that survives both modes.
     */
    private static TicketSigner.Claims signedTicket(ServerPlayerEntity player,
                                                    MatchJoinC2SPacket packet) {
        TicketSigner.Claims claims = TicketSigner.verify(ticketSecret(), packet.token());
        if (claims == null
                || !claims.matchId().equals(packet.matchId())
                || !claims.mapId().equals(ArenaRegistry.normalize(packet.mapId()))) {
            return null;
        }
        boolean samePlayer = claims.playerId().equals(player.getUuid())
                || (!claims.playerName().isBlank()
                && claims.playerName().equalsIgnoreCase(player.getGameProfile().getName()));
        return samePlayer ? claims : null;
    }

    private final ServerWorld world;
    private final ArenaInstance instance;
    private final RoundController controller;
    private final Set<UUID> ready = new HashSet<>();
    /** The last accepted hit on each victim, for the kill marker and its headshot flag. */
    private final Map<UUID, LastHit> lastHits = new HashMap<>();
    /** Round number of the killcam already sent to each player. */
    private final Map<UUID, Integer> killcamAnswered = new HashMap<>();

    /** A hit the round accepted, kept until the victim's death is seen. */
    private record LastHit(UUID shooter, boolean headshot, float damage, double distance) {
    }

    /** Id of the match this service is playing, from the queue or the command. */
    private String matchId;
    /** How long a ready team still gets to reopen the loadout before the round starts. */
    private static final int LOADOUT_CHANGE_WINDOW_TICKS = 60;

    private int ticks;
    /** Tick the current LOADOUT started on, for the change-class window. */
    private int loadoutEnteredTick;
    private MatchPhase lastPhase;
    private boolean introSent;
    private boolean savingPaused;
    private MatchState.MatchSnapshot lastSnapshot;

    public MatchService(ServerWorld world, ArenaInstance instance) {
        this.world = world;
        this.instance = instance;
        this.controller = new RoundController(world, instance);
        this.controller.state().liveGate(this::canStartMatch);
        this.lastPhase = this.controller.state().phase();
    }

    /** True when at least one non-spectator player sits on each side. */
    /**
     * True when enough humans have seated for this server's minimum. With a
     * minimum of one the empty side is filled by the bot skip at round start,
     * so a single player can play a full match alone.
     */
    private boolean canStartMatch() {
        int humans = 0;
        for (RoundController.PlayerStats line : this.controller.stats()) {
            if (!line.spectator()) {
                humans++;
            }
        }
        int minimum = Math.max(1,
                com.tacticalmc.config.ModConfigs.get().minPlayersToStart);
        return humans >= minimum && (bothSidesSeated() || minimum == 1);
    }

    public boolean bothSidesSeated() {
        int attackers = 0;
        int defenders = 0;
        for (RoundController.PlayerStats line : this.controller.stats()) {
            if (line.spectator()) {
                continue;
            }
            if (line.team() == Team.ALPHA) {
                attackers++;
            } else if (line.team() == Team.BRAVO) {
                defenders++;
            }
        }
        return MatchStartGate.canStart(attackers, defenders);
    }

    public RoundController controller() {
        return this.controller;
    }

    public ArenaInstance instance() {
        return this.instance;
    }

    public ServerWorld world() {
        return this.world;
    }

    public String matchId() {
        return this.matchId;
    }

    /**
     * Arms the service for a ticket without starting its clock. This is the
     * first client's arrival; the match waits in QUEUE until both signed sides
     * have actually seated.
     */
    public void awaitMatch(String matchId) {
        this.matchId = matchId;
        com.tacticalmc.matchmaking.ArenaPresence.busy(this.instance.arena().id(), matchId);
    }

    /**
     * The one start gate: both side counts must be positive. The first arrival
     * returns false and leaves the match waiting; the second arrival starts it.
     */
    public boolean startWhenReady() {
        if (this.matchId == null || !canStartMatch()) {
            return false;
        }
        if (this.controller.state().phase() != MatchPhase.QUEUE) {
            return this.controller.started();
        }
        return start(this.matchId);
    }

    public boolean start(String matchId) {
        boolean started = this.controller.start(matchId);
        if (started) {
            // The footage plays in daylight; an arena world saved at night made
            // every round a dark scene.
            this.world.setTimeOfDay(6000L);
            this.matchId = matchId;
            // One match per server: tell the coordinator this map is taken so it
            // stops dealing new players to a world that cannot seat them.
            com.tacticalmc.matchmaking.ArenaPresence.busy(this.instance.arena().id(), matchId);
            // Armed for the whole match: blocks changed between rounds are put
            // back too, and the arena's own reset disarms around itself.
            this.instance.journal(true);
            this.lastPhase = this.controller.state().phase();
            this.introSent = false;
            this.setSavingPaused(true);
            this.broadcastState();
        }
        return started;
    }

    public void stop() {
        // Free the map first: the next group may queue while the arena is reset.
        com.tacticalmc.matchmaking.ArenaPresence.free(this.instance.arena().id());
        // Put the map back before saving is allowed again, so a shutdown save
        // writes the pristine arena instead of the round's damage.
        this.instance.journal(false);
        this.instance.reset();
        this.controller.stop();
        this.setSavingPaused(false);
        this.matchId = null;
        this.ready.clear();
        this.lastHits.clear();
        this.lastSnapshot = null;
        if (active == this) {
            active = null;
        }
        // The controller dropped its players with the match, so tell everyone
        // still online directly: the HUD has to go away on its own.
        broadcastEmptyQueue(this.world.getServer());
    }

    /**
     * Keeps a running match's map in memory: the world stops writing chunks, so
     * the map on disk is never modified by a round. Restored with the arena on
     * stop, before the server's own shutdown save runs.
     */
    private void setSavingPaused(boolean paused) {
        if (this.savingPaused == paused) {
            return;
        }
        this.savingPaused = paused;
        this.world.savingDisabled = paused;
        if (paused) {
            LOGGER.info("B4C holds {} in memory: world saving paused, the map on disk stays untouched",
                    this.world.getRegistryKey().getValue());
        } else {
            LOGGER.info("World saving resumed for {}", this.world.getRegistryKey().getValue());
        }
    }

    /**
     * The only way into a match. The signed ticket names the side, so nothing
     * downstream has to guess or rebalance it.
     */
    private void seat(ServerPlayerEntity player, TicketSigner.Claims claims) {
        if (player == null || claims == null) {
            return;
        }
        Team side = Team.byRole(claims.team());
        RoundController.Participant seated = this.controller.join(player, side);
        this.sendLoadoutState(player);
        // One line per player tying the signed claim to what the match actually
        // holds; the lobby label and the scoreboard read this same participant.
        LOGGER.info("Seat {}: ticket team {} -> RoundController {}",
                player.getGameProfile().getName(), claims.team(),
                seated == null || seated.team() == null ? "SPECTATOR" : seated.team().role());
    }


    public void leave(ServerPlayerEntity player) {
        if (player != null) {
            this.ready.remove(player.getUuid());
        }
        this.controller.leave(player);
    }

    /** One server tick: advance the match and push what changed. */
    public void tick() {
        this.ticks++;
        this.controller.tick();
        MatchPhase phase = this.controller.state().phase();
        if (phase != MatchPhase.QUEUE && !this.controller.hasHumans()) {
            // Nobody is left to play: a disconnected last player, a lone
            // spectator, or a match started from the console with an empty
            // server. Left alone it would run the whole clock with saving
            // paused and no one to see it.
            LOGGER.info("Match {} has no players left; closing it", this.matchId);
            this.stop();
            return;
        }
        if (phase == MatchPhase.QUEUE && this.lastPhase != MatchPhase.QUEUE) {
            // The podium played out: put the map back, let the world save again
            // and free the slot, instead of keeping a finished match alive.
            // Players still connected to the finished world would send a new
            // queue ticket over that same connection, so the match-finding
            // screen could never connect to the fresh match: send them back to
            // the multiplayer menu to queue again.
            LOGGER.info("Match {} finished; back to the queue", this.matchId);
            MinecraftServer server = this.world.getServer();
            if (server != null) {
                for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                    player.networkHandler.disconnect(Text.literal(
                            "Match over. Queue again from the B4C Lobby."));
                }
            }
            this.stop();
            return;
        }
        if (phase == MatchPhase.QUEUE && !this.controller.hasHumans()) {
            // A waiting client left before its teammate arrived. Nothing is
            // seated, so release the map instead of leaving a stale service.
            LOGGER.info("Match {} lost its waiting client; closing the held map", this.matchId);
            this.stop();
            return;
        }
        if (phase != this.lastPhase) {
            this.lastPhase = phase;
            if (phase == MatchPhase.MAP_INTRO) {
                this.broadcastIntro();
            }
            if (phase == MatchPhase.CELEBRATION) {
                PodiumS2CPacket row = MatchPackets.podium(this.controller);
                for (ServerPlayerEntity player : this.world.getServer().getPlayerManager().getPlayerList()) {
                    this.send(player, row);
                }
            }
            if (phase == MatchPhase.LIVE) {
                // The round has started, so no client may keep the loadout over
                // it. The state packet usually closes it, but a client that
                // missed the LIVE state (slow frame, screen opened from a stale
                // snapshot) would otherwise stand blind through the round.
                for (ServerPlayerEntity player : this.controller.players()) {
                    this.send(player, new CloseLoadoutS2CPacket());
                }
            }
            if (phase == MatchPhase.ROUND_END) {
                LOGGER.info("Round {} ended: {} won ({})", this.controller.state().round(),
                        this.controller.state().roundWinner(),
                        this.controller.state().roundReason());
            }
            if (phase == MatchPhase.MATCH_END) {
                LOGGER.info("Match {} ended after round {} ({})", this.matchId,
                        this.controller.state().round(),
                        this.controller.state().roundReason());
            }
            if (phase == MatchPhase.LOADOUT) {
                // A ready is kept for the whole match, so the class and guns a
                // player picked in round one are not asked for again: only a
                // player who never readied (or joined late) gets the screen,
                // and the round starts as soon as they are ready too. stop()
                // clears the set for the next match. The short window below
                // leaves time to press the loadout key and change the pick.
                this.loadoutEnteredTick = this.ticks;
                this.broadcastOptions();
                this.broadcastLoadoutState();
            }
        }
        this.updateLoadoutStart();
        MatchState.MatchSnapshot snapshot = this.controller.state().snapshot();
        if (!snapshot.equals(this.lastSnapshot)) {
            this.lastSnapshot = snapshot;
            this.broadcastState();
        }
        phase = this.controller.state().phase();
        if (phase == MatchPhase.LOADOUT && this.ticks % 20 == 0) {
            this.broadcastLoadoutState();
        }
        if (this.ticks % 20 == 0) {
            this.broadcastScoreboard();
        }
        if (phase == MatchPhase.LIVE && this.ticks % WAYPOINT_INTERVAL == 0) {
            this.broadcastWaypoints();
        }
    }

    /** Routes an authorised-or-not hit into the controller and confirms it to the shooter. */
    public boolean hit(ServerPlayerEntity shooter, ServerPlayerEntity victim, float damage,
                       boolean headshot, String weaponId, double distance) {
        boolean applied = this.controller.applyHit(shooter, victim, damage, headshot, weaponId, distance);
        if (applied) {
            this.lastHits.put(victim.getUuid(), new LastHit(shooter.getUuid(), headshot, damage, distance));
            this.send(shooter, new HitmarkerS2CPacket(headshot, false, damage, distance));
        }
        return applied;
    }

    /** Records the death, then tells every client about it (and the killer about the kill marker). */
    public void death(ServerPlayerEntity victim, ServerPlayerEntity killer, String weaponId) {
        death(victim, killer, weaponId, nameOf(killer));
    }

    /**
     * @param killerName the player or mob name; the client cannot know it for a
     *                   bot or a mob, and its killcam shows "Killed by: ..."
     */
    public void death(ServerPlayerEntity victim, ServerPlayerEntity killer, String weaponId,
                      String killerName) {
        // The victim learns who killed it even when the server has no replay
        // frames: the client's own killcam needs the name only.
        this.send(victim, new com.tacticalmc.network.packet.s2c.KillcamS2CPacket(
                killerName == null ? "" : killerName, nameOf(victim),
                weaponId == null ? "" : weaponId, this.controller.state().round(),
                java.util.List.of()));
        LastHit last = this.lastHits.remove(victim.getUuid());
        this.controller.onDeath(victim, killer, weaponId);
        Team killerTeam = killer == null ? null : this.controller.teamOf(killer.getUuid());
        Team victimTeam = this.controller.teamOf(victim.getUuid());
        boolean headshot = last != null && last.headshot()
                && (killer == null || last.shooter().equals(killer.getUuid()));
        int streak = killer == null || this.controller.killstreaks() == null
                ? 0 : this.controller.killstreaks().kills(killer.getUuid());
        KillfeedS2CPacket feed = new KillfeedS2CPacket(
                nameOf(killer),
                nameOf(victim),
                weaponId == null ? "" : weaponId,
                tagOf(killerTeam),
                tagOf(victimTeam),
                headshot,
                false,
                streak);
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, feed);
        }
        if (killer != null) {
            float damage = last == null ? 0.0F : last.damage();
            double distance = last == null ? 0.0D : last.distance();
            this.send(killer, new HitmarkerS2CPacket(headshot, true, damage, distance));
        }
        this.broadcastScoreboard();
    }

    /** Sends the authored camera path once when the map-intro phase begins. */
    private void broadcastIntro() {
        if (this.introSent) {
            return;
        }
        this.introSent = true;
        IntroS2CPacket packet = IntroPacketBuilder.build(this.instance.arena());
        if (packet == null) {
            return;
        }
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, packet);
        }
    }

    private static String nameOf(ServerPlayerEntity player) {
        return player == null ? "WORLD" : player.getName().getString();
    }

    private static String tagOf(Team team) {
        return team == null ? "" : team.tag();
    }

    /** Validates and stores the loadout choice; slot ids must belong to the class. */
    public boolean selectLoadout(ServerPlayerEntity player, SelectLoadoutC2SPacket packet) {
        if (player == null || packet == null) {
            return false;
        }
        GameClass chosen = GameClass.byId(packet.classId());
        if (!chosen.id().equalsIgnoreCase(packet.classId() == null ? "" : packet.classId().trim())) {
            return false;
        }
        String primaryId = packet.primaryId() == null ? "" : packet.primaryId().trim();
        String secondaryId = packet.secondaryId() == null ? "" : packet.secondaryId().trim();
        if (!offeredPrimary(primaryId) || !offeredSecondary(secondaryId)
                || !belongsToGadget(chosen, packet.gadgetId())) {
            return false;
        }
        LoadoutStore.select(player.getUuid(), chosen.id(), primaryId, secondaryId);
        this.sendLoadoutState(player);
        return true;
    }

    public void ready(ServerPlayerEntity player, boolean ready) {
        if (player == null) {
            return;
        }
        if (ready) {
            this.ready.add(player.getUuid());
        } else {
            this.ready.remove(player.getUuid());
        }
        this.broadcastLoadoutState();
    }

    public boolean isReady(UUID playerId) {
        return playerId != null && this.ready.contains(playerId);
    }

    /**
     * The loadout clock always runs its ten seconds: when it reaches zero the
     * round goes live and a player who never picked keeps their stored choice or
     * the class default, which is the auto-choose. READY is the only early exit:
     * once every team player is ready the round starts without waiting it out,
     * after a three-second window in which the loadout key can still reopen the
     * screen and un-ready the player.
     */
    private void updateLoadoutStart() {
        MatchState match = this.controller.state();
        if (match.phase() != MatchPhase.LOADOUT) {
            return;
        }
        if (this.ticks - this.loadoutEnteredTick < LOADOUT_CHANGE_WINDOW_TICKS) {
            return;
        }
        if (this.allReady()) {
            match.advancePhase();
        }
    }

    /** True when the match has at least one team player and every one of them is ready. */
    private boolean allReady() {
        int teamPlayers = 0;
        for (RoundController.Participant participant : this.controller.participants()) {
            if (participant.team() == null || participant.spectator()) {
                continue;
            }
            teamPlayers++;
            if (!this.ready.contains(participant.id())) {
                return false;
            }
        }
        return teamPlayers > 0;
    }

    /** {@code G}: deploys the drone when it is ready, otherwise a no-op until the camera exists. */
    public boolean droneControl(ServerPlayerEntity player, DroneControlC2SPacket packet) {
        if (player == null || packet == null) {
            return false;
        }
        if (packet.exit()) {
            return this.controller.endDrone(player);
        }
        return this.controller.deploy(player, Killstreak.DRONE);
    }

    /** Answers a dead player's request with this round's killcam, when one was recorded. */
    public Optional<KillcamBuffer.Replay> killcamRequest(ServerPlayerEntity player, int round) {
        if (player == null || round != this.controller.state().round()) {
            return Optional.empty();
        }
        // One replay per player and round: the client retries on its own when a
        // packet is lost, and an unthrottled answer was ~20 KB per request.
        Integer answered = this.killcamAnswered.get(player.getUuid());
        if (answered != null && answered == round) {
            return Optional.empty();
        }
        Optional<KillcamBuffer.Replay> replay = this.controller.replayFor(player.getUuid());
        replay.ifPresent(value -> {
            this.killcamAnswered.put(player.getUuid(), round);
            this.send(player, MatchPackets.killcam(value));
        });
        return replay;
    }

    public void broadcastState() {
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, MatchPackets.state(this.controller, player));
        }
    }

    /**
     * Tells everyone online that the match is over. The controller has already
     * dropped its players by then, so this cannot go through {@link #broadcastState()}:
     * without it the client keeps the last snapshot (and its HUD) forever.
     */
    private void broadcastEmptyQueue(MinecraftServer server) {
        if (server == null) {
            return;
        }
        MatchStateS2CPacket state = MatchPackets.none();
        ScoreboardS2CPacket board = new ScoreboardS2CPacket(java.util.List.of());
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            this.send(player, state);
            this.send(player, board);
        }
    }

    public void broadcastScoreboard() {
        ScoreboardS2CPacket packet = MatchPackets.scoreboard(this.controller);
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, packet);
        }
    }

    /** Per-player markers, because defenders do not see an unfound hostage. */
    public void broadcastWaypoints() {
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, MatchPackets.waypoints(this.controller, player));
        }
    }

    public void broadcastOptions() {
        LoadoutOptionsS2CPacket packet = MatchPackets.loadoutOptions();
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, packet);
        }
    }

    public void broadcastLoadoutState() {
        LoadoutStateS2CPacket packet = MatchPackets.loadoutState(this.controller, this::isReady);
        for (ServerPlayerEntity player : this.controller.players()) {
            this.send(player, packet);
        }
    }

    public void sendLoadoutState(ServerPlayerEntity player) {
        this.send(player, MatchPackets.loadoutState(this.controller, this::isReady));
    }

    /** Blank means "the class's own gun"; anything else must be a primary the screen offers. */
    private boolean offeredPrimary(String id) {
        return id.isEmpty() || LoadoutService.isPrimary(id);
    }

    /** Blank means "the class's own gun"; anything else must be a secondary the screen offers. */
    private boolean offeredSecondary(String id) {
        return id.isEmpty() || LoadoutService.isSecondary(id);
    }

    /** True when {@code id} is blank or one of the gadgets this class hands out. */
    private boolean belongsToGadget(GameClass gameClass, String id) {
        if (id == null || id.isBlank()) {
            return true;
        }
        String value = id.trim();
        for (GameClass.GadgetStack stack : gameClass.gadgets()) {
            if (value.equals(CgmBridge.id(stack.gadget().itemKey()))) {
                return true;
            }
        }
        return false;
    }

    private void send(ServerPlayerEntity player, S2CPacket packet) {
        if (player == null || player.networkHandler == null) {
            return;
        }
        try {
            PacketHandler.send(player, packet);
        } catch (RuntimeException e) {
            LOGGER.warn("Could not send {} to {}", packet.id(), player.getName().getString(), e);
        }
    }
}
