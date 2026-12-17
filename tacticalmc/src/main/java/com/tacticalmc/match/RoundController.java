package com.tacticalmc.match;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaInstance;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.entity.BotEntity;
import com.tacticalmc.killcam.KillcamBuffer;
import com.tacticalmc.killstreak.Killstreak;
import com.tacticalmc.killstreak.KillstreakManager;
import com.tacticalmc.loadout.LoadoutService;
import com.tacticalmc.loadout.LoadoutStore;
import com.tacticalmc.network.PacketHandler;
import com.tacticalmc.network.packet.s2c.DroneCameraS2CPacket;
import com.tacticalmc.registry.ModRegistries;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The server's one authority over a match: it ticks {@link MatchState} through
 * every phase and does the phase work — assigning sides as players join,
 * rebuilding the arena, spawning and kitting both teams, starting the hostage
 * objective and the killstreaks, recording hits and deaths into the killcam
 * buffer, and deciding the round from eliminations, the rescue or the clock.
 *
 * <p>It is also the match's {@link MatchRoster}: other rules ask it who is on
 * which side and who is still up rather than keeping their own copy. Damage and
 * deaths arrive through {@link #applyHit} and {@link #onDeath}, which Task 16
 * calls from the weapon and entity events; a hit is refused for friendly fire,
 * for anyone already dead and outside a live round.
 *
 * <p>Score follows the spec: {@value #KILL_SCORE} per kill, plus the drone's
 * {@code +50} from the killstreak manager. A dead player becomes a spectator for
 * the rest of the round and every participant is respawned and re-kitted when
 * the next round goes live.
 */
public final class RoundController implements MatchRoster {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-round");

    /** Score for one kill, straight from the spec. */
    public static final int KILL_SCORE = 100;
    /** Reason strings shared with the result screens. */
    public static final String REASON_ELIMINATED = "TEAM ELIMINATED";
    public static final String REASON_RESCUED = "HOSTAGE RESCUED";
    /** How long after their last hit on a victim a shooter still earns an assist. */
    public static final int ASSIST_WINDOW_TICKS = 100;

    /** One player's live state in the match. */
    public static final class Participant {
        private final ServerPlayerEntity player;
        private final String name;
        private Team team;
        private boolean alive;
        private boolean spectator;
        private int kills;
        private int deaths;
        /** Kills and deaths of the round now running; reset when the next round goes live. */
        private int roundKills;
        private int roundDeaths;
        private int assists;

        private Participant(ServerPlayerEntity player, Team team, boolean spectator) {
            this.player = player;
            this.name = player.getName().getString();
            this.team = team;
            this.spectator = spectator;
        }

        public ServerPlayerEntity player() {
            return this.player;
        }

        public UUID id() {
            return this.player.getUuid();
        }

        public String name() {
            return this.name;
        }

        public Team team() {
            return this.team;
        }

        public boolean alive() {
            return this.alive;
        }

        public boolean spectator() {
            return this.spectator;
        }

        public int kills() {
            return this.kills;
        }

        public int deaths() {
            return this.deaths;
        }

        /** Kills in the round that just ended, not the whole match. */
        public int roundKills() {
            return this.roundKills;
        }

        /** Deaths in the round that just ended, not the whole match. */
        public int roundDeaths() {
            return this.roundDeaths;
        }

        public int assists() {
            return this.assists;
        }
    }

    /** Immutable line for the scoreboard and packets. */
    public record PlayerStats(UUID id, String name, Team team, boolean alive, boolean spectator,
                              int kills, int deaths, int assists, int score) {
    }

    private final ServerWorld world;
    private final ArenaInstance instance;
    private final MatchState state = new MatchState();
    private final Map<UUID, Participant> participants = new LinkedHashMap<>();
    /**
     * Server-side bot squadmates. They are real entities and real scoreboard
     * rows, but never fake network clients: they hold a spawn, keep the side
     * seated and give the human players the 6v6 read the mode is built around.
     */
    private final List<BotSeat> bots = new ArrayList<>();
    private static final String[] BOT_NAMES = {
            "McYum", "Sipover", "Remlo", "ChuckNasty", "Froggers", "FroggyDude",
            "Tickle", "SocksApollo", "Nick"
    };
    private final Map<UUID, KillcamBuffer.Replay> replays = new HashMap<>();
    /** Every accepted hit this round, for the scoreboard's assists. */
    private final AssistLedger hitLedger = new AssistLedger();
    private int roundTicks;
    /** Players each side had when this round went live, so an empty side never "wins". */
    private int roundAttackers;
    private int roundDefenders;

    /** One bot seat: a real combatant entity plus its scoreboard row. */
    private static final class BotSeat {
        private final UUID id = UUID.randomUUID();
        private final String name;
        private final Team team;
        private BotEntity entity;
        private boolean alive = true;

        private BotSeat(String name, Team team, BotEntity entity) {
            this.name = name;
            this.team = team;
            this.entity = entity;
        }
    }

    private HostageObjective objective;
    private KillstreakManager killstreaks;
    private KillcamBuffer killcam;
    private boolean started;
    private Arena.PodiumRow podiumCameraRow;

    public RoundController(ServerWorld world, ArenaInstance instance) {
        if (world == null || instance == null) {
            throw new IllegalArgumentException("world and arena are required");
        }
        this.world = world;
        this.instance = instance;
        this.state.setListener(this::onPhaseChanged);
        this.state.onCelebration(this::celebrate);
    }

    public MatchState state() {
        return this.state;
    }

    public Arena arena() {
        return this.instance.arena();
    }

    /** The row packet selected by the celebration run; null outside a celebration. */
    public Arena.PodiumRow podiumCameraRow() {
        return this.podiumCameraRow;
    }

    public ArenaInstance instance() {
        return this.instance;
    }

    public boolean started() {
        return this.started;
    }

    public HostageObjective objective() {
        return this.objective;
    }

    public KillstreakManager killstreaks() {
        return this.killstreaks;
    }

    public KillcamBuffer killcam() {
        return this.killcam;
    }

    /** Starts round one of a match on the controller's arena. */
    public boolean start(String matchId) {
        if (this.started || this.state.phase() != MatchPhase.QUEUE) {
            return false;
        }
        this.started = true;
        this.state.start(matchId, this.instance.arena().id());
        LOGGER.info("Match {} started on {}", matchId, this.instance.arena().id());
        return true;
    }

    /**
     * Adds a player on the side their signed ticket names. Only a ticket seats a
     * player, so the lobby label, the scoreboard and this controller all read the
     * same team instead of balancing arrivals a second time.
     */
    public Participant join(ServerPlayerEntity player, Team team) {
        if (player == null || team == null) {
            return null;
        }
        Participant existing = this.participants.get(player.getUuid());
        if (existing != null) {
            return existing;
        }
        // MAP_INTRO and LOADOUT are still the briefing: a player whose ticket
        // arrives a second after the first has not missed the round and must
        // not be parked in spectator mode for the rest of the match.
        boolean late = this.started && this.state.phase() != MatchPhase.QUEUE
                && this.state.phase() != MatchPhase.MATCH_FOUND
                && this.state.phase() != MatchPhase.MAP_INTRO
                && this.state.phase() != MatchPhase.LOADOUT;
        Participant participant = new Participant(player, late ? null : team, late);
        this.participants.put(player.getUuid(), participant);
        if (late) {
            spectate(player);
        }
        return participant;
    }

    /** True while at least one connected human is still part of this match. */
    public boolean hasHumans() {
        return !this.participants.isEmpty();
    }

    /** Forgets a player; a live round ends by elimination if their side is emptied. */
    public void leave(ServerPlayerEntity player) {
        if (player == null) {
            return;
        }
        Participant participant = this.participants.remove(player.getUuid());
        if (participant != null && participant.alive) {
            participant.alive = false;
        }
        this.replays.remove(player.getUuid());
        this.hitLedger.forget(player.getUuid());
    }

    /** One server tick of the whole match. */
    public void tick() {
        if (!this.started) {
            return;
        }
        this.state.tick();
        if (this.state.phase() == MatchPhase.LIVE) {
            tickLive();
        }
        keepPlayersInArena();
    }

    /**
     * A player who dies and respawns inside a match comes back at the world
     * spawn, which sits above the arena. The respawn packet can also arrive
     * after the round-start teleport, so the client keeps the surface position
     * and the server rejects every step as "moved too quickly". Anything this
     * far above or below the arena floor goes back to its team spawn.
     */
    private void keepPlayersInArena() {
        MatchPhase phase = this.state.phase();
        if (phase != MatchPhase.LOADOUT && phase != MatchPhase.LIVE) {
            return;
        }
        double floorY = this.instance.arena().center().y();
        int index = 0;
        for (Participant participant : this.participants.values()) {
            ServerPlayerEntity player = participant.player;
            if (player == null || participant.spectator || !participant.alive || participant.team == null) {
                continue;
            }
            if (Math.abs(player.getY() - floorY) <= 12.0D) {
                continue;
            }
            LOGGER.info("{} came back outside the arena; returning them to the {} spawn",
                    participant.name, participant.team);
            teleport(player, this.instance.arena().spawnFor(participant.team, index++), 0.0F, 0.0F);
        }
    }

    /**
     * Authorises a hit and records it for the killcam.
     *
     * @return true when the damage should be applied
     */
    public boolean applyHit(ServerPlayerEntity shooter, ServerPlayerEntity victim, float damage,
                            boolean headshot, String weaponId, double distance) {
        if (!this.state.live() || shooter == null || victim == null) {
            return false;
        }
        Participant from = this.participants.get(shooter.getUuid());
        Participant to = this.participants.get(victim.getUuid());
        if (from == null || to == null || !from.alive || !to.alive) {
            return false;
        }
        if (from.team == null || from.team == to.team) {
            return false;
        }
        if (this.killcam != null) {
            this.killcam.recordHit(shooter.getUuid(), victim.getUuid(), damage, headshot, weaponId, distance);
        }
        this.hitLedger.recordHit(victim.getUuid(), shooter.getUuid(), damage, this.roundTicks);
        return true;
    }

    /** Records a death: stats, killcam, hostage drop, killstreak and spectator. */
    public void onDeath(ServerPlayerEntity victim, ServerPlayerEntity killer, String weaponId) {
        if (victim == null) {
            return;
        }
        Participant fallen = this.participants.get(victim.getUuid());
        if (fallen == null || !fallen.alive) {
            return;
        }
        fallen.alive = false;
        fallen.deaths++;
        fallen.roundDeaths++;
        Participant slayer = killer == null ? null : this.participants.get(killer.getUuid());
        if (slayer != null && slayer.alive) {
            slayer.kills++;
            slayer.roundKills++;
        }
        awardAssists(fallen, slayer);
        if (this.killcam != null) {
            this.killcam.recordDeath(victim, killer, weaponId);
            this.killcam.replayFor(victim.getUuid()).ifPresent(replay ->
                    this.replays.put(victim.getUuid(), replay));
        }
        if (this.objective != null && victim.getUuid().equals(this.objective.carrier())) {
            this.objective.onCarrierDeath(victim.getPos());
        }
        if (slayer != null && slayer.team != null && this.killstreaks != null) {
            this.killstreaks.recordKill(killer, slayer.team);
        }
        if (this.state.live()) {
            spectate(victim);
        }
        updateAlive();
    }

    /** Marks a combat bot down; the next live tick sees the new alive count. */
    public void onBotDeath(BotEntity entity) {
        if (entity == null) {
            return;
        }
        for (BotSeat bot : this.bots) {
            if (bot.entity == entity) {
                if (!bot.alive) {
                    return;
                }
                bot.alive = false;
                LOGGER.info("{} ({}) is down", bot.name, bot.team);
                updateAlive();
                return;
            }
        }
    }

    /** Deploys one of the player's killstreaks. */
    public boolean deploy(ServerPlayerEntity player, Killstreak streak) {
        if (player == null || this.killstreaks == null) {
            return false;
        }
        Participant participant = this.participants.get(player.getUuid());
        return participant != null && this.killstreaks.deploy(player, participant.team, streak);
    }

    /** Ends the player's live drone early (the same {@code G} toggles the camera off). */
    public boolean endDrone(ServerPlayerEntity player) {
        return player != null && this.killstreaks != null
                && this.killstreaks.endDrone(player.getUuid());
    }

    /** The killcam recorded for a dead player this round, if any. */
    public Optional<KillcamBuffer.Replay> replayFor(UUID victim) {
        return Optional.ofNullable(victim == null ? null : this.replays.get(victim));
    }

    public int score(UUID playerId) {
        Participant participant = playerId == null ? null : this.participants.get(playerId);
        if (participant == null) {
            return 0;
        }
        int bonus = this.killstreaks == null ? 0 : this.killstreaks.bonusScore(playerId);
        return participant.kills * KILL_SCORE + bonus;
    }

    /** Every player in the match, for the TAB board and packets. */
    public List<PlayerStats> stats() {
        List<PlayerStats> lines = new ArrayList<>(this.participants.size() + this.bots.size());
        for (Participant participant : this.participants.values()) {
            lines.add(new PlayerStats(participant.id(), participant.name(), participant.team,
                    participant.alive, participant.spectator, participant.kills, participant.deaths,
                    participant.assists, score(participant.id())));
        }
        for (BotSeat bot : this.bots) {
            lines.add(new PlayerStats(bot.id, bot.name, bot.team, bot.alive, false, 0, 0, 0, 0));
        }
        return lines;
    }

    public Collection<Participant> participants() {
        return List.copyOf(this.participants.values());
    }

    /** Ends the match and returns to the queue, taking every effect down. */
    public void stop() {
        cleanup();
        this.state.reset();
        this.started = false;
    }

    // ---- MatchRoster ----

    @Override
    public Collection<ServerPlayerEntity> players() {
        List<ServerPlayerEntity> players = new ArrayList<>(this.participants.size());
        for (Participant participant : this.participants.values()) {
            players.add(participant.player);
        }
        return players;
    }

    @Override
    public Team teamOf(UUID playerId) {
        Participant participant = playerId == null ? null : this.participants.get(playerId);
        return participant == null ? null : participant.team;
    }

    @Override
    public boolean isAlive(UUID playerId) {
        Participant participant = playerId == null ? null : this.participants.get(playerId);
        return participant != null && participant.alive;
    }

    // ---- phase work ----

    private void onPhaseChanged(MatchPhase from, MatchPhase to, MatchState matchState) {
        LOGGER.info("Phase {} -> {} (round {}, {}-{}, {} s)", from, to, matchState.round(),
                matchState.attackerScore(), matchState.defenderScore(), matchState.secondsRemaining());
        switch (to) {
            case LIVE -> beginLive();
            case ROUND_END -> {
                endLive();
                // One career line per player for the round that just ended,
                // then the list goes out so the lobby can show it.
                CareerLog.record(this);
                for (Participant participant : this.participants.values()) {
                    if (participant.player != null) {
                        PacketHandler.send(participant.player,
                                new com.tacticalmc.network.packet.s2c.CareerS2CPacket(
                                        CareerLog.entries(participant.id())));
                    }
                }
            }
            case QUEUE -> cleanup();
            default -> {
            }
        }
    }

    private void beginLive() {
        // Each round starts with its own kills and deaths; the match totals and
        // the scoreboard keep running, the career line records only this round.
        for (Participant participant : this.participants.values()) {
            participant.roundKills = 0;
            participant.roundDeaths = 0;
        }
        this.instance.reset();
        this.killcam = new KillcamBuffer(this.state.round());
        this.replays.clear();
        this.hitLedger.clear();
        this.roundTicks = 0;
        this.objective = new HostageObjective(this.world, this.instance.arena(), this, new HostageObjective.Listener() {
            @Override
            public void onFound() {
            }

            @Override
            public void onTaken(UUID carrier) {
            }

            @Override
            public void onDropped(Vec3d where) {
            }

            @Override
            public void onRescued(UUID carrier) {
                RoundController.this.onRescued(carrier);
            }
        });
        this.killstreaks = new KillstreakManager(this.world, this.instance.arena(), this,
                new KillstreakManager.Listener() {
                    @Override
                    public void onUnlocked(UUID playerId, Killstreak streak) {
                    }

                    @Override
                    public void onDeployed(UUID playerId, Killstreak streak, Vec3d where) {
                        if (streak != Killstreak.DRONE) {
                            return;
                        }
                        ServerPlayerEntity owner = RoundController.this.world.getServer()
                                .getPlayerManager().getPlayer(playerId);
                        int anchor = RoundController.this.killstreaks.droneAnchorId(playerId);
                        if (owner != null && anchor >= 0) {
                            PacketHandler.send(owner, new DroneCameraS2CPacket(
                                    DroneCameraS2CPacket.Action.ENTER, anchor,
                                    where.x, where.y, where.z, owner.getYaw(), owner.getPitch(),
                                    KillstreakManager.DRONE_DURATION_TICKS, 6.0F));
                        }
                    }

                    @Override
                    public void onDroneEnded(UUID playerId) {
                        ServerPlayerEntity owner = RoundController.this.world.getServer()
                                .getPlayerManager().getPlayer(playerId);
                        if (owner != null) {
                            PacketHandler.send(owner, new DroneCameraS2CPacket(
                                    DroneCameraS2CPacket.Action.EXIT, -1,
                                    0.0D, 0.0D, 0.0D, 0.0F, 0.0F, 0, 0.0F));
                        }
                    }
                });
        // fillBots is the one fill/seat/discard path: it keeps the seats from
        // the previous round, tops both sides up and seats every bot again.
        fillBots();
        spawnTeam(Team.ALPHA);
        spawnTeam(Team.BRAVO);
        this.objective.beginRound();
        this.killstreaks.beginRound();
        updateAlive();
        this.roundAttackers = aliveCount(Team.ALPHA);
        this.roundDefenders = aliveCount(Team.BRAVO);
        LOGGER.info("Round {} live on {} ({} attackers, {} defenders)", this.state.round(),
                this.instance.arena().id(), this.roundAttackers, this.roundDefenders);
    }

    private void endLive() {
        if (this.objective != null) {
            this.objective.stop();
        }
        if (this.killstreaks != null) {
            this.killstreaks.endRound();
        }
        updateAlive();
    }

    private void celebrate() {
        Team winner = this.state.matchWinner();
        if (winner == null) {
            return;
        }
        Arena.PodiumLayout podium = this.instance.arena().podiumLayout();
        java.util.List<CelebrationRun.Actor> actors = new ArrayList<>();
        for (Participant participant : this.participants.values()) {
            actors.add(new CelebrationRun.Actor("player:" + participant.id(), participant.name(),
                    participant.team, true));
        }
        for (BotSeat bot : this.bots) {
            actors.add(new CelebrationRun.Actor("bot:" + bot.id, bot.name, bot.team, false));
        }
        CelebrationRun.run(podium, this.instance.arena().podiumRow(),
                this.instance.arena().spectatorPoint(), winner, actors, this.state, new CelebrationRun.Port() {
                    @Override
                    public void writeBlock(PodiumStageBuilder.Position pos, PodiumStageBuilder.Kind kind) {
                        var state = kind == PodiumStageBuilder.Kind.QUARTZ
                                ? Blocks.SMOOTH_QUARTZ.getDefaultState()
                                : Blocks.AIR.getDefaultState();
                        world.setBlockState(new BlockPos(pos.x(), pos.y(), pos.z()), state, Block.NOTIFY_ALL);
                    }

                    @Override
                    public void seat(CelebrationRun.Actor actor, ArenaPoint point, boolean tagVisible) {
                        Participant human = findParticipant(actor.key());
                        if (human != null) {
                            human.alive = true;
                            human.spectator = false;
                            setGameMode(human.player, GameMode.SURVIVAL);
                            teleportExact(human.player, point, 0.0F, 0.0F);
                            return;
                        }
                        BotSeat bot = findBot(actor.key());
                        if (bot != null) {
                            seatBot(bot, winner, point, true, tagVisible);
                        }
                    }

                    @Override
                    public void spectator(CelebrationRun.Actor actor, ArenaPoint point) {
                        Participant human = findParticipant(actor.key());
                        if (human != null) {
                            setGameMode(human.player, GameMode.SPECTATOR);
                            teleportExact(human.player, point, 0.0F, 10.0F);
                        }
                    }

                    @Override
                    public void discard(CelebrationRun.Actor actor) {
                        BotSeat bot = findBot(actor.key());
                        if (bot != null) {
                            discardBot(bot);
                            bots.remove(bot);
                        }
                    }

                    @Override
                    public void camera(Arena.PodiumRow row) {
                        podiumCameraRow = row;
                    }

                    @Override
                    public void phase(String phase) {
                        if (!"CELEBRATION".equals(phase) || state.phase() != MatchPhase.CELEBRATION) {
                            throw new IllegalStateException("celebration phase mismatch");
                        }
                    }
                });
    }

    private Participant findParticipant(String key) {
        for (Participant participant : this.participants.values()) {
            if (("player:" + participant.id()).equals(key)) {
                return participant;
            }
        }
        return null;
    }

    private BotSeat findBot(String key) {
        for (BotSeat bot : this.bots) {
            if (("bot:" + bot.id).equals(key)) {
                return bot;
            }
        }
        return null;
    }

    /**
     * The one seat path for a bot, used by both the live fill and the
     * celebration. A dead or missing entity is replaced, then the seat is
     * positioned, healed, frozen when requested and given its name visibility.
     */
    private BotEntity seatBot(BotSeat bot, Team team, ArenaPoint point,
                              boolean frozen, boolean nameVisible) {
        BotEntity entity = bot.entity;
        if (entity == null || !entity.isAlive()) {
            discardBot(bot);
            entity = spawnBot(bot.name, team, point);
            if (entity == null) {
                bot.alive = false;
                return null;
            }
            bot.entity = entity;
        }
        bot.alive = true;
        entity.setHealth(entity.getMaxHealth());
        entity.refreshPositionAndAngles(point.x() + 0.5D, point.y(),
                point.z() + 0.5D, frozen ? 0.0F : (team == Team.ALPHA ? 180.0F : 0.0F),
                0.0F);
        if (frozen) {
            // Face the front of the stage square on with the head level, like
            // the winners in the reference: a leftover fight head turn or the
            // old downward pitch read as staring at the floor from the camera.
            entity.setYaw(0.0F);
            entity.setPitch(0.0F);
            entity.setHeadYaw(0.0F);
            entity.setBodyYaw(0.0F);
        }
        entity.setVelocity(0.0D, 0.0D, 0.0D);
        entity.setTarget(null);
        entity.getNavigation().stop();
        entity.setAiDisabled(frozen);
        entity.setCustomNameVisible(nameVisible);
        if (!frozen && this.objective != null) {
            entity.setObjective(this.objective.position());
        }
        if (frozen) {
            LOGGER.info("Podium seat: {} ({}) at {}, {}, {}", bot.name, team,
                    point.x(), point.y(), point.z());
        }
        return entity;
    }

    /** Discards a seat's entity and leaves the seat reusable for a later round. */
    private static void discardBot(BotSeat bot) {
        if (bot.entity != null) {
            BotLifecycle.discard(new BotLifecycle.Handle() {
                @Override
                public boolean alive() {
                    return bot.entity != null && bot.entity.isAlive();
                }

                @Override
                public void discard() {
                    bot.entity.discard();
                }
            });
            bot.entity = null;
        }
        bot.alive = false;
    }


    private void cleanup() {
        this.podiumCameraRow = null;
        if (this.objective != null) {
            this.objective.stop();
            this.objective = null;
        }
        if (this.killstreaks != null) {
            this.killstreaks.endRound();
            this.killstreaks = null;
        }
        if (this.killcam != null) {
            this.killcam.clear();
        }
        this.replays.clear();
        this.hitLedger.clear();
        this.participants.clear();
        clearBots();
    }

    private void clearBots() {
        for (BotSeat bot : this.bots) {
            discardBot(bot);
        }
        this.bots.clear();
    }

    /**
     * Tops each side up to six with real player-model combatants. A dead human
     * remains a seat for the match, so this can never add a seventh body after
     * a death. Called from {@link #beginLive()} before the human squads are
     * spawned; every existing bot seat is revived or replaced, so the
     * scoreboard, the alive counts and the round log all read the same
     * six-a-side roster even after a bot died last round.
     */
    private void fillBots() {
        for (Team team : Team.values()) {
            int humans = countHumans(team);
            // A dead bot is not a living seat. Remove it first so the plan
            // spawns a replacement and the next round is exactly 6v6 again.
            java.util.Iterator<BotSeat> dead = this.bots.iterator();
            while (dead.hasNext()) {
                BotSeat bot = dead.next();
                if (bot.team == team && (bot.entity == null || !bot.entity.isAlive())) {
                    discardBot(bot);
                    dead.remove();
                }
            }
            int present = countBots(team);
            BotRoster.Plan plan = BotRoster.plan(humans, present);
            for (int discarded = 0; discarded < plan.discard(); discarded++) {
                for (int index = this.bots.size() - 1; index >= 0; index--) {
                    if (this.bots.get(index).team == team) {
                        discardBot(this.bots.get(index));
                        this.bots.remove(index);
                        break;
                    }
                }
            }
            for (int index = 0; index < plan.spawn(); index++) {
                String name = BOT_NAMES[(this.bots.size() + index) % BOT_NAMES.length];
                BotEntity entity = spawnBot(name, team, this.instance.arena().spawnFor(team, humans + index));
                if (entity == null) {
                    continue;
                }
                this.bots.add(new BotSeat(name, team, entity));
            }
            int botIndex = 0;
            for (BotSeat bot : this.bots) {
                if (bot.team != team) {
                    continue;
                }
                ArenaPoint point = this.instance.arena().spawnFor(team, humans + botIndex++);
                seatBot(bot, team, point, false, true);
            }
            LOGGER.info("Bot fill: {} {} combatants ({}v{})", countBots(team), team,
                    countBots(Team.ALPHA) + countHumans(Team.ALPHA),
                    countBots(Team.BRAVO) + countHumans(Team.BRAVO));
        }
    }

    /** Only the opponents of the bot's team are valid targets, never a spectator. */
    private boolean isEnemy(LivingEntity target, Team team) {
        if (target instanceof ServerPlayerEntity player) {
            Participant participant = this.participants.get(player.getUuid());
            return participant != null && participant.alive && participant.team != null
                    && participant.team != team && !player.isSpectator();
        }
        if (target instanceof BotEntity bot) {
            return bot.team() != team && bot.isAlive();
        }
        return false;
    }

    /** Creates, configures and spawns one bot at a point; the only bot factory. */
    private BotEntity spawnBot(String name, Team team, ArenaPoint point) {
        BotEntity entity = ModRegistries.BOT.create(this.world);
        if (entity == null) {
            return null;
        }
        entity.setCustomName(Text.literal(name).formatted(
                team == Team.ALPHA ? Formatting.AQUA : Formatting.RED));
        entity.setCustomNameVisible(true);
        entity.setTeam(team);
        entity.setEnemyTest(target -> isEnemy(target, team));
        entity.setDeathListener(this::onBotDeath);
        entity.setHealth(entity.getMaxHealth());
        entity.refreshPositionAndAngles(point.x() + 0.5D, point.y(), point.z() + 0.5D,
                team == Team.ALPHA ? 180.0F : 0.0F, 0.0F);
        this.world.spawnEntity(entity);
        return entity;
    }

    private int countBots(Team team) {
        int count = 0;
        for (BotSeat bot : this.bots) {
            if (bot.team == team) {
                count++;
            }
        }
        return count;
    }

    private int countHumans(Team team) {
        int count = 0;
        for (Participant participant : this.participants.values()) {
            if (participant.team == team) {
                count++;
            }
        }
        return count;
    }

    private void tickLive() {
        this.roundTicks++;
        if (this.killcam != null) {
            this.killcam.tick(alivePlayers());
        }
        if (this.objective != null) {
            this.objective.tick();
            if (this.roundTicks % 20 == 0) {
                Vec3d point = this.objective.position();
                for (BotSeat bot : this.bots) {
                    if (bot.alive) {
                        bot.entity.setObjective(point);
                    }
                }
            }
        }
        if (this.killstreaks != null) {
            this.killstreaks.tick();
        }
        updateAlive();
        checkEliminations();
    }

    /**
     * Places a player on their team spawn once their client reports a player
     * entity. The spawnTeam teleport is sent during LOADOUT, which can be
     * before the client finished loading the world: a position packet without
     * a client player is dropped, and the client then keeps the join position
     * (the world spawn, far above the arena). Asking the client removes the
     * guesswork.
     */
    public void onSpawnReady(ServerPlayerEntity player) {
        if (player == null || !this.state.live()
                && this.state.phase() != MatchPhase.LOADOUT
                && this.state.phase() != MatchPhase.MAP_INTRO) {
            return;
        }
        Participant participant = this.participants.get(player.getUuid());
        if (participant == null || participant.spectator || participant.team == null) {
            return;
        }
        int index = 0;
        for (Participant other : this.participants.values()) {
            if (other.team == participant.team && other != participant) {
                index++;
            }
        }
        ArenaPoint spawn = this.instance.arena().spawnFor(participant.team, index);
        String was = String.format("%.1f %.1f %.1f", player.getX(), player.getY(), player.getZ());
        teleport(player, spawn, participant.team == Team.ALPHA ? 180.0F : 0.0F, 0.0F);
        LOGGER.info("client {} ready phase={} from=({}) -> {} spawn ({})",
                participant.name, this.state.phase(), was, participant.team, spawn);
    }

    /**
     * Re-sends the spawn teleport one and three seconds into the round. A client
     * that is still loading when the round starts can miss the first position
     * packet and then keeps a position the server rejects as "moved too
     * quickly". Only a player the server still sees on the spawn point is
     * moved, so anyone who already walked out is left alone.
     */
    private void updateAlive() {
        this.state.setAlive(Team.ALPHA, aliveCount(Team.ALPHA));
        this.state.setAlive(Team.BRAVO, aliveCount(Team.BRAVO));
    }

    private List<ServerPlayerEntity> alivePlayers() {
        List<ServerPlayerEntity> players = new ArrayList<>();
        for (Participant participant : this.participants.values()) {
            if (participant.alive) {
                players.add(participant.player);
            }
        }
        return players;
    }

    private int aliveCount(Team team) {
        int alive = 0;
        for (Participant participant : this.participants.values()) {
            if (participant.alive && participant.team == team) {
                alive++;
            }
        }
        for (BotSeat bot : this.bots) {
            if (bot.alive && bot.team == team) {
                alive++;
            }
        }
        return alive;
    }

    /**
     * Credits every enemy who hit the victim inside {@link #ASSIST_WINDOW_TICKS},
     * except the killer themselves. A hit that old has healed out of the fight.
     */
    private void awardAssists(Participant fallen, Participant slayer) {
        UUID killer = slayer == null ? null : slayer.id();
        for (UUID helperId : this.hitLedger.assisters(fallen.id(), killer, this.roundTicks, ASSIST_WINDOW_TICKS)) {
            Participant helper = this.participants.get(helperId);
            if (helper == null || helper.team == null || helper.team == fallen.team) {
                continue;
            }
            helper.assists++;
        }
    }

    private void checkEliminations() {
        if (this.state.phase() != MatchPhase.LIVE) {
            return;
        }
        int attackers = aliveCount(Team.ALPHA);
        int defenders = aliveCount(Team.BRAVO);
        if (attackers + defenders == 0) {
            return;
        }
        // Only a side that actually fielded players can be eliminated. A queue
        // that timed out with a handful of players is a real match: an empty
        // side must not hand the round away the moment it goes live.
        if (attackers == 0 && this.roundAttackers > 0) {
            this.state.endRound(Team.BRAVO, REASON_ELIMINATED);
        } else if (defenders == 0 && this.roundDefenders > 0) {
            this.state.endRound(Team.ALPHA, REASON_ELIMINATED);
        }
    }

    private void spawnTeam(Team team) {
        int index = 0;
        for (Participant participant : this.participants.values()) {
            if (participant.team != team) {
                continue;
            }
            ServerPlayerEntity player = participant.player;
            participant.alive = true;
            participant.spectator = false;
            setGameMode(player, GameMode.SURVIVAL);
            player.setHealth(player.getMaxHealth());
            player.clearStatusEffects();
            player.extinguish();
            player.getHungerManager().setFoodLevel(20);
            LoadoutService.apply(player, LoadoutStore.get(player.getUuid()));
            teleport(player, this.instance.arena().spawnFor(team, index++), team == Team.ALPHA ? 180.0F : 0.0F, 0.0F);
        }
    }

    private void spectate(ServerPlayerEntity player) {
        Participant participant = this.participants.get(player.getUuid());
        if (participant != null) {
            participant.alive = false;
            participant.spectator = true;
        }
        setGameMode(player, GameMode.SPECTATOR);
        // The spectator point floats above the arena on purpose; flooring it
        // would put a spectator in the middle of the fight.
        teleportExact(player, this.instance.arena().spectatorPoint(), 0.0F, 25.0F);
    }

    /** Gamemode is a network operation; a player without a connection keeps theirs. */
    private void setGameMode(ServerPlayerEntity player, GameMode mode) {
        if (player.networkHandler != null && player.interactionManager != null) {
            player.changeGameMode(mode);
        }
    }

    private void teleport(ServerPlayerEntity player, ArenaPoint point, float yaw, float pitch) {
        // Load the chunk first: an unloaded chunk reports air, so a spawn that
        // sits against a wall looked standable and the player suffocated the
        // moment the chunk loaded.
        this.world.getChunk(point.x() >> 4, point.z() >> 4);
        double y = safeStandY(point.x(), point.y(), point.z());
        String was = String.format("%.1f %.1f %.1f", player.getX(), player.getY(), player.getZ());
        player.teleport(this.world, point.x() + 0.5D, y, point.z() + 0.5D, yaw, pitch);
        String now = String.format("%.1f %.1f %.1f", player.getX(), player.getY(), player.getZ());
        LOGGER.info("spawn {} phase={} from=({}) to=({}) sent={}",
                player.getName().getString(), this.state.phase(), was, now, !was.equals(now));
        clearSpawnSpace(player);
    }

    /**
     * A spawn marker can sit inside a decorated block. Clearing the feet and head
     * blocks is safe because the position is an authored spawn, and it guarantees
     * the player never starts a round suffocating.
     */
    private void clearSpawnSpace(ServerPlayerEntity player) {
        BlockPos feet = player.getBlockPos();
        clearIfBlocked(feet, player);
        clearIfBlocked(feet.up(), player);
    }

    private void clearIfBlocked(BlockPos pos, ServerPlayerEntity player) {
        if (this.world.getBlockState(pos).getCollisionShape(this.world, pos).isEmpty()) {
            return;
        }
        this.world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        LOGGER.warn("Cleared a block at spawn {} for {}", pos.toShortString(),
                player.getName().getString());
    }

    /** A camera destination that must keep its authored height. */
    private void teleportExact(ServerPlayerEntity player, ArenaPoint point, float yaw, float pitch) {
        player.teleport(this.world, point.x() + 0.5D, point.y(), point.z() + 0.5D, yaw, pitch);
    }

    /**
     * The authored spots assume the map's floor sits at the listed Y. A map whose
     * floor is lower — or a spot that ended up over air — would drop the player
     * into the void the moment the round goes live, so stand them on the nearest
     * floor below the spot; a spot buried by snow uses the nearest floor above.
     * The authored Y is kept when it already has a floor under it and two free
     * blocks for the player.
     */
    private double safeStandY(int x, int authoredY, int z) {
        if (hasFloor(x, authoredY, z)) {
            return authoredY;
        }
        for (int floor = authoredY - 1; floor > this.world.getBottomY(); floor--) {
            if (hasFloor(x, floor, z)) {
                return floor;
            }
        }
        // Snow drifts and decorated ground bury an authored spot; the nearest
        // floor can just as well be above it.
        for (int floor = authoredY + 1; floor < this.world.getTopY(); floor++) {
            if (hasFloor(x, floor, z)) {
                return floor;
            }
        }
        LOGGER.warn("No floor around spawn {},{},{}; keeping the authored height", x, authoredY, z);
        return authoredY;
    }

    /**
     * True when {@code y} is standable: a block with collision below and no
     * collision at the feet or head. Snow layers, grass and carpets do not have
     * collision, so they do not make an otherwise open spot unstandable.
     */
    private boolean hasFloor(int x, int y, int z) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        if (this.world.getBlockState(pos.set(x, y - 1, z))
                .getCollisionShape(this.world, pos).isEmpty()) {
            return false;
        }
        return this.world.getBlockState(pos.set(x, y, z))
                .getCollisionShape(this.world, pos).isEmpty()
                && this.world.getBlockState(pos.set(x, y + 1, z))
                .getCollisionShape(this.world, pos).isEmpty();
    }

    private void onRescued(UUID carrier) {
        this.state.endRound(Team.ALPHA, REASON_RESCUED);
    }

}
