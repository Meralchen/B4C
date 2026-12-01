package com.tacticalmc.killstreak;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.match.MatchRoster;
import com.tacticalmc.match.Team;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Counts a round's kills and runs the three server-side killstreaks.
 *
 * <p>Kills are per round and per player: the counter unlocks a streak the moment
 * a threshold is reached, awarding the spec's {@value #DRONE_BONUS_SCORE} score
 * with the drone. Each streak can be deployed once a round by its owner, and the
 * effects are authoritative here:
 *
 * <ul>
 *   <li>UAV — twenty seconds in which {@link #uavActive(Team)} is true, so the
 *       HUD can draw live enemy contacts for that side without any extra
 *       information reaching the other one.</li>
 *   <li>Drone — an invisible armour stand anchor two blocks ahead of the owner
 *       for eight seconds; the client camera switch is the client's job, the
 *       timer and the one-per-round limit are here.</li>
 *   <li>Airstrike — eight explosions spaced five blocks along the yard, starting
 *       twenty ticks after deployment, damaging living enemies of the deploying
 *       side with falloff and leaving blocks untouched.</li>
 * </ul>
 *
 * <p>Nothing happens outside {@link #beginRound()}: a kill before the round
 * starts, or after it ends, changes nothing.
 */
public final class KillstreakManager {
    /** Twenty seconds of UAV intel. */
    public static final int UAV_DURATION_TICKS = 400;
    /** Eight seconds of drone camera, as the spec's `G` line says. */
    public static final int DRONE_DURATION_TICKS = 160;
    /** Score granted when the drone unlocks, straight from the spec. */
    public static final int DRONE_BONUS_SCORE = 50;
    /** How far ahead of the owner the drone anchor sits. */
    public static final double DRONE_FORWARD = 2.0D;
    /** Explosions in one airstrike. */
    public static final int AIRSTRIKE_EXPLOSIONS = 8;
    /** Ticks from deployment to the first explosion. */
    public static final int AIRSTRIKE_FIRST_DELAY_TICKS = 20;
    /** Ticks between two explosions. */
    public static final int AIRSTRIKE_INTERVAL_TICKS = 6;
    /** Blocks between two explosions on the line. */
    public static final double AIRSTRIKE_SPACING = 5.0D;
    /** Damage radius of one explosion. */
    public static final double AIRSTRIKE_RADIUS = 4.0D;
    /** Damage at the centre of an explosion, before falloff. */
    public static final float AIRSTRIKE_DAMAGE = 18.0F;

    /** Told when a streak unlocks, deploys or a drone ends. */
    public interface Listener {
        void onUnlocked(UUID playerId, Killstreak streak);

        void onDeployed(UUID playerId, Killstreak streak, Vec3d where);

        void onDroneEnded(UUID playerId);
    }

    private final ServerWorld world;
    private final Arena arena;
    private final MatchRoster roster;
    private final Listener listener;

    private final Map<UUID, Integer> kills = new HashMap<>();
    private final Map<UUID, Integer> bonusScore = new HashMap<>();
    private final Map<UUID, Set<Killstreak>> unlocked = new HashMap<>();
    private final Map<UUID, Set<Killstreak>> used = new HashMap<>();
    private final Map<Team, Integer> uavUntil = new EnumMap<>(Team.class);
    private final Map<UUID, DroneState> drones = new HashMap<>();
    private final List<PendingAirstrike> airstrikes = new ArrayList<>();

    private int tick;
    private boolean running;

    public KillstreakManager(ServerWorld world, Arena arena, MatchRoster roster, Listener listener) {
        if (world == null || arena == null || roster == null) {
            throw new IllegalArgumentException("world, arena and roster are required");
        }
        this.world = world;
        this.arena = arena;
        this.roster = roster;
        this.listener = listener;
    }

    /** Opens a fresh round: counters, used streaks and effects all reset. */
    public void beginRound() {
        reset();
        this.running = true;
    }

    /** Closes the round and takes every effect down, drones and strikes included. */
    public void endRound() {
        reset();
        this.running = false;
    }

    public boolean running() {
        return this.running;
    }

    /**
     * Adds one kill to the player's round total and returns the streak it
     * unlocked, or null when the threshold was not reached.
     */
    public Killstreak recordKill(ServerPlayerEntity killer, Team team) {
        if (!this.running || killer == null || team == null) {
            return null;
        }
        UUID id = killer.getUuid();
        int total = this.kills.merge(id, 1, Integer::sum);
        for (Killstreak streak : Killstreak.values()) {
            if (total < streak.kills()) {
                continue;
            }
            Set<Killstreak> owned = this.unlocked.computeIfAbsent(id, key -> EnumSet.noneOf(Killstreak.class));
            if (owned.add(streak)) {
                if (streak == Killstreak.DRONE) {
                    this.bonusScore.merge(id, DRONE_BONUS_SCORE, Integer::sum);
                }
                if (this.listener != null) {
                    this.listener.onUnlocked(id, streak);
                }
                return streak;
            }
        }
        return null;
    }

    public int kills(UUID playerId) {
        return playerId == null ? 0 : this.kills.getOrDefault(playerId, 0);
    }

    /** Score the streak system has awarded, which the match adds to the player's total. */
    public int bonusScore(UUID playerId) {
        return playerId == null ? 0 : this.bonusScore.getOrDefault(playerId, 0);
    }

    public boolean isUnlocked(UUID playerId, Killstreak streak) {
        Set<Killstreak> owned = this.unlocked.get(playerId);
        return owned != null && owned.contains(streak);
    }

    public boolean isUsed(UUID playerId, Killstreak streak) {
        Set<Killstreak> deployed = this.used.get(playerId);
        return deployed != null && deployed.contains(streak);
    }

    /** Every streak a player has unlocked this round, in ladder order. */
    public Set<Killstreak> unlocked(UUID playerId) {
        Set<Killstreak> owned = this.unlocked.get(playerId);
        return owned == null ? Set.of() : Collections.unmodifiableSet(owned);
    }

    /** True when the streak is unlocked, unused and the match is running. */
    public boolean isReady(UUID playerId, Killstreak streak) {
        return this.running && isUnlocked(playerId, streak) && !isUsed(playerId, streak);
    }

    /**
     * Deploys an unlocked streak once for the round.
     *
     * @return true when the effect started
     */
    public boolean deploy(ServerPlayerEntity player, Team team, Killstreak streak) {
        if (!this.running || player == null || team == null || streak == null) {
            return false;
        }
        if (!isReady(player.getUuid(), streak)) {
            return false;
        }
        Vec3d where = player.getPos();
        switch (streak) {
            case UAV -> this.uavUntil.put(team, this.tick + UAV_DURATION_TICKS);
            case DRONE -> {
                DroneState drone = deployDrone(player);
                if (drone == null) {
                    return false;
                }
                this.drones.put(player.getUuid(), drone);
                where = drone.anchor().getPos();
            }
            case AIRSTRIKE -> this.airstrikes.add(new PendingAirstrike(player.getUuid(), team,
                    airstrikeLine(), this.tick + AIRSTRIKE_FIRST_DELAY_TICKS, 0));
        }
        this.used.computeIfAbsent(player.getUuid(), key -> EnumSet.noneOf(Killstreak.class)).add(streak);
        if (this.listener != null) {
            this.listener.onDeployed(player.getUuid(), streak, where);
        }
        return true;
    }

    public boolean uavActive(Team team) {
        Integer until = team == null ? null : this.uavUntil.get(team);
        return until != null && until > this.tick;
    }

    /** Ticks of UAV left for a side, 0 when there is none. */
    public int uavRemainingTicks(Team team) {
        Integer until = team == null ? null : this.uavUntil.get(team);
        return until == null ? 0 : Math.max(0, until - this.tick);
    }

    public boolean droneActive(UUID playerId) {
        DroneState drone = this.drones.get(playerId);
        return drone != null && drone.untilTick() > this.tick;
    }

    /** The drone anchor's position, or null when the player has no drone up. */
    public Vec3d droneAnchor(UUID playerId) {
        DroneState drone = this.drones.get(playerId);
        return drone == null ? null : drone.anchor().getPos();
    }

    /** Airstrikes that have not finished their line yet. */
    public int pendingAirstrikes() {
        return this.airstrikes.size();
    }

    /** One server tick: expire the UAVs and drones, walk the airstrike lines. */
    public void tick() {
        this.tick++;
        for (Team team : Team.values()) {
            Integer until = this.uavUntil.get(team);
            if (until != null && until <= this.tick) {
                this.uavUntil.remove(team);
            }
        }
        Iterator<Map.Entry<UUID, DroneState>> drones = this.drones.entrySet().iterator();
        while (drones.hasNext()) {
            Map.Entry<UUID, DroneState> entry = drones.next();
            if (entry.getValue().untilTick() <= this.tick) {
                entry.getValue().anchor().discard();
                drones.remove();
                if (this.listener != null) {
                    this.listener.onDroneEnded(entry.getKey());
                }
            }
        }
        for (PendingAirstrike strike : new ArrayList<>(this.airstrikes)) {
            while (strike.index < strike.points.size() && strike.nextTick <= this.tick) {
                detonate(strike, strike.points.get(strike.index));
                strike.index++;
                strike.nextTick += AIRSTRIKE_INTERVAL_TICKS;
            }
            if (strike.index >= strike.points.size()) {
                this.airstrikes.remove(strike);
            }
        }
    }

    private void reset() {
        this.kills.clear();
        this.bonusScore.clear();
        this.unlocked.clear();
        this.used.clear();
        this.uavUntil.clear();
        for (DroneState drone : this.drones.values()) {
            drone.anchor().discard();
        }
        this.drones.clear();
        this.airstrikes.clear();
    }

    private DroneState deployDrone(ServerPlayerEntity player) {
        ArmorStandEntity anchor = EntityType.ARMOR_STAND.create(this.world);
        if (anchor == null) {
            return null;
        }
        Vec3d ahead = player.getPos().add(player.getRotationVec(1.0F).multiply(DRONE_FORWARD)).add(0.0D, 1.2D, 0.0D);
        anchor.refreshPositionAndAngles(ahead.x, ahead.y, ahead.z, player.getYaw(), 0.0F);
        anchor.setInvisible(true);
        anchor.setNoGravity(true);
        anchor.setInvulnerable(true);
        anchor.setSilent(true);
        anchor.setCustomName(Text.literal("Drone"));
        this.world.spawnEntity(anchor);
        return new DroneState(anchor, this.tick + DRONE_DURATION_TICKS);
    }

    /** Eight points five blocks apart along the yard's long axis. */
    private List<Vec3d> airstrikeLine() {
        ArenaPoint centre = this.arena.center();
        List<Vec3d> points = new ArrayList<>(AIRSTRIKE_EXPLOSIONS);
        double half = (AIRSTRIKE_EXPLOSIONS - 1) * AIRSTRIKE_SPACING / 2.0D;
        for (int index = 0; index < AIRSTRIKE_EXPLOSIONS; index++) {
            points.add(new Vec3d(centre.x() + 0.5D + index * AIRSTRIKE_SPACING - half,
                    centre.y() + 0.5D, centre.z() + 0.5D));
        }
        return points;
    }

    private void detonate(PendingAirstrike strike, Vec3d at) {
        this.world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        this.world.playSound(null, at.x, at.y, at.z,
                SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 1.0F, 1.0F);
        ServerPlayerEntity owner = this.roster.player(strike.owner);
        for (ServerPlayerEntity victim : this.roster.players()) {
            if (victim == null || this.roster.teamOf(victim.getUuid()) == strike.team
                    || !this.roster.isAlive(victim.getUuid())) {
                continue;
            }
            double distance = victim.getPos().distanceTo(at);
            if (distance > AIRSTRIKE_RADIUS) {
                continue;
            }
            float damage = (float) (AIRSTRIKE_DAMAGE * Math.max(0.25D, 1.0D - distance / AIRSTRIKE_RADIUS));
            victim.damage(this.world.getDamageSources().explosion(null, owner), damage);
        }
    }

    private record DroneState(ArmorStandEntity anchor, int untilTick) {
    }

    private static final class PendingAirstrike {
        private final UUID owner;
        private final Team team;
        private final List<Vec3d> points;
        private int nextTick;
        private int index;

        private PendingAirstrike(UUID owner, Team team, List<Vec3d> points, int nextTick, int index) {
            this.owner = owner;
            this.team = team;
            this.points = points;
            this.nextTick = nextTick;
            this.index = index;
        }
    }
}
