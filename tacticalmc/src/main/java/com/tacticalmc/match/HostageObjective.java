package com.tacticalmc.match;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.arena.ArenaPoint;
import com.tacticalmc.entity.HostageEntity;
import com.tacticalmc.network.PacketHandler;
import com.tacticalmc.network.packet.s2c.ObjectiveStateS2CPacket;
import com.tacticalmc.registry.ModRegistries;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * The hostage round objective, all server-side: the bound villager waits in the
 * cabin, the first attacker within seven blocks finds it, and an attacker takes
 * it with the pickup key, an empty-hand right-click, or by walking into it
 * (the NPC leaves the world and the carrier glows for two minutes). A carrier
 * who dies drops it where they fell, and a carrier inside the arena's
 * extraction circle rescues it. The state the HUD shows (waiting, carried with
 * the carrier and the distance left, rescued) goes to every player in the
 * round as an {@link ObjectiveStateS2CPacket}.
 *
 * <p>The objective never ends the round itself: {@link Listener} is told what
 * happened so the round controller (Task 15) can award the win. Everything it
 * needs to know about players — who is on which side, who is alive — comes from
 * the {@link MatchRoster} the controller owns, so nothing here guesses at match
 * state.
 */
public final class HostageObjective {
    /** The hostage appears after this many blocks and announces itself once. */
    public static final double FOUND_RANGE = 7.0;
    /** How close an attacker must right-click to take the hostage. */
    public static final double PICKUP_RANGE = 5.0;
    /** Two minutes of carrier glow, as the spec's objective line says. */
    public static final int CARRIER_GLOW_TICKS = 2400;
    /** Walking this close takes the hostage without aiming or a free key. */
    public static final double CONTACT_PICKUP_RANGE = 1.75;

    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-objective");

    private static HostageObjective active;

    /** The objective currently in play, or null between rounds. */
    public static HostageObjective active() {
        return active;
    }

    /**
     * Entry point for a right-click on the hostage entity.
     *
     * @return true when this call took the hostage
     */
    public static boolean tryPickup(Entity hostage, PlayerEntity player) {
        HostageObjective objective = active;
        if (objective == null || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return false;
        }
        return objective.pickup(serverPlayer, hostage);
    }

    /**
     * Entry point for the pickup key: takes the active hostage when the player
     * is close enough to it. A gun in the hand intercepts right-click for
     * aiming, so the key is the reliable way to pick the hostage up in a fight.
     */
    public static boolean tryPickupNearest(ServerPlayerEntity player) {
        HostageObjective objective = active;
        if (objective == null || objective.entity == null || player == null) {
            return false;
        }
        if (player.squaredDistanceTo(objective.entity) > PICKUP_RANGE * PICKUP_RANGE) {
            return false;
        }
        return objective.pickup(player, objective.entity);
    }

    /** Told about each objective event; the round controller awards the wins. */
    public interface Listener {
        void onFound();

        void onTaken(UUID carrier);

        void onDropped(Vec3d where);

        void onRescued(UUID carrier);
    }

    /** Where the hostage is in the round. */
    public enum State {
        /** No round running. */
        IDLE,
        /** Standing at its point (in the cabin or where it was dropped). */
        WAITING,
        /** Carried by an attacker, invisible to the world. */
        TAKEN,
        /** Extracted; the round is already won. */
        RESCUED
    }

    private final ServerWorld world;
    private final Arena arena;
    private final MatchRoster roster;
    private final Listener listener;

    private HostageEntity entity;
    private State state = State.IDLE;
    private UUID carrier;
    private int glowTicks;
    private boolean found;
    private int carryTicks;
    private Vec3d dropPosition;

    public HostageObjective(ServerWorld world, Arena arena, MatchRoster roster, Listener listener) {
        if (world == null || arena == null || roster == null) {
            throw new IllegalArgumentException("world, arena and roster are required");
        }
        this.world = world;
        this.arena = arena;
        this.roster = roster;
        this.listener = listener;
    }

    /** Starts a round: the hostage appears on its point and becomes pickable. */
    public void beginRound() {
        HostageObjective previous = active;
        if (previous != null && previous != this) {
            previous.stop();
        }
        this.state = State.WAITING;
        this.carrier = null;
        this.glowTicks = 0;
        this.found = false;
        this.dropPosition = null;
        spawnAt(Vec3d.ofCenter(blockPos(this.arena.hostage() != null ? this.arena.hostage() : this.arena.center())));
        active = this;
        broadcastState();
    }

    /** Ends the round and removes the hostage, glowing carriers included. */
    public void stop() {
        if (this.carrier != null) {
            ServerPlayerEntity carrierPlayer = this.roster.player(this.carrier);
            if (carrierPlayer != null) {
                carrierPlayer.setGlowing(false);
            }
        }
        discardEntity();
        this.state = State.IDLE;
        this.carrier = null;
        this.glowTicks = 0;
        if (active == this) {
            active = null;
        }
        broadcastState();
    }

    /** One server tick of the objective: the found trigger, the glow and extraction. */
    public void tick() {
        if (this.state == State.WAITING) {
            announceIfFound();
            this.autoPickup();
            return;
        }
        if (this.state != State.TAKEN || this.carrier == null) {
            return;
        }
        ServerPlayerEntity carrierPlayer = this.roster.player(this.carrier);
        if (carrierPlayer == null || !this.roster.isAlive(this.carrier)) {
            return;
        }
        if (this.glowTicks > 0) {
            this.glowTicks--;
            if (this.glowTicks == 0) {
                carrierPlayer.setGlowing(false);
            }
        }
        this.carryTicks++;
        if (this.carryTicks % 20 == 0) {
            broadcastState();
        }
        if (this.arena.extraction() != null && this.carryTicks % 100 == 0) {
            ArenaPoint extraction = this.arena.extraction();
            double distance = carrierPlayer.getPos().distanceTo(Vec3d.ofCenter(
                    new BlockPos(extraction.x(), extraction.y(), extraction.z())));
            LOGGER.info("{} is carrying the hostage ({} blocks from extraction)",
                    carrierPlayer.getName().getString(), Math.round(distance));
        }
        if (insideExtraction(carrierPlayer)) {
            rescue(carrierPlayer);
        }
    }

    /** The carrier died: the hostage drops where they fell and waits again. */
    public void onCarrierDeath(Vec3d where) {
        if (this.state != State.TAKEN || this.carrier == null) {
            return;
        }
        ServerPlayerEntity carrierPlayer = this.roster.player(this.carrier);
        if (carrierPlayer != null) {
            carrierPlayer.setGlowing(false);
        }
        Vec3d drop = where != null ? where
                : Vec3d.ofCenter(blockPos(this.arena.hostage() != null ? this.arena.hostage() : this.arena.center()));
        this.carrier = null;
        this.glowTicks = 0;
        this.carryTicks = 0;
        this.state = State.WAITING;
        this.dropPosition = drop;
        LOGGER.info("The hostage was dropped at {}", drop);
        spawnAt(drop);
        this.world.playSound(null, drop.x, drop.y, drop.z,
                ModRegistries.HOSTAGE_LOST, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        if (this.listener != null) {
            this.listener.onDropped(drop);
        }
        broadcastState();
    }

    public State state() {
        return this.state;
    }

    public boolean isWaiting() {
        return this.state == State.WAITING;
    }

    public boolean isTaken() {
        return this.state == State.TAKEN;
    }

    public boolean isRescued() {
        return this.state == State.RESCUED;
    }

    /** True once an attacker has been within range, or the hostage was taken. */
    public boolean isFound() {
        return this.found;
    }

    public UUID carrier() {
        return this.carrier;
    }

    /** Ticks of carrier glow left, 0 once it has expired or the hostage dropped. */
    public int glowTicks() {
        return this.glowTicks;
    }

    /** The hostage entity while it is in the world; null while carried. */
    public HostageEntity entity() {
        return this.entity;
    }

    /** Where the hostage is: the carrier's feet while carried, else the entity or last drop. */
    public Vec3d position() {
        if (this.state == State.TAKEN && this.carrier != null) {
            ServerPlayerEntity carrierPlayer = this.roster.player(this.carrier);
            if (carrierPlayer != null) {
                return carrierPlayer.getPos();
            }
        }
        if (this.entity != null && !this.entity.isRemoved()) {
            return this.entity.getPos();
        }
        return this.dropPosition != null ? this.dropPosition : Vec3d.ofCenter(blockPos(this.arena.center()));
    }

    private static BlockPos blockPos(ArenaPoint point) {
        return new BlockPos(point.x(), point.y(), point.z());
    }

    /** Where the last carrier died, or null when the hostage has not been dropped. */
    public Vec3d dropPosition() {
        return this.dropPosition;
    }

    public Arena arena() {
        return this.arena;
    }

    private boolean pickup(ServerPlayerEntity player, Entity hostage) {
        if (this.state != State.WAITING || this.entity == null || hostage != this.entity) {
            return false;
        }
        if (this.roster.teamOf(player.getUuid()) != Team.ALPHA || !this.roster.isAlive(player.getUuid())) {
            return false;
        }
        if (player.squaredDistanceTo(this.entity) > PICKUP_RANGE * PICKUP_RANGE) {
            return false;
        }
        this.state = State.TAKEN;
        this.carrier = player.getUuid();
        this.glowTicks = CARRIER_GLOW_TICKS;
        this.carryTicks = 0;
        this.found = true;
        LOGGER.info("{} picked up the hostage", player.getName().getString());
        player.setGlowing(true);
        Vec3d at = player.getPos();
        discardEntity();
        this.world.playSound(null, at.x, at.y, at.z,
                ModRegistries.HOSTAGE_TAKEN, SoundCategory.PLAYERS, 1.0F, 1.0F);
        if (this.listener != null) {
            this.listener.onTaken(player.getUuid());
        }
        broadcastState();
        return true;
    }

    /**
     * An attacker who walks into the hostage takes it. The interaction key and
     * the empty-hand right-click both work, but a gun, a pack keybinding or a
     * missed crosshair must not leave the objective impossible to start.
     */
    private boolean autoPickup() {
        if (this.entity == null) {
            return false;
        }
        for (ServerPlayerEntity player : this.roster.players()) {
            if (this.roster.teamOf(player.getUuid()) != Team.ALPHA || !this.roster.isAlive(player.getUuid())) {
                continue;
            }
            if (player.squaredDistanceTo(this.entity) <= CONTACT_PICKUP_RANGE * CONTACT_PICKUP_RANGE) {
                return this.pickup(player, this.entity);
            }
        }
        return false;
    }

    private void announceIfFound() {
        if (this.found || this.entity == null) {
            return;
        }
        for (ServerPlayerEntity player : this.roster.players()) {
            if (this.roster.teamOf(player.getUuid()) != Team.ALPHA || !this.roster.isAlive(player.getUuid())) {
                continue;
            }
            if (player.squaredDistanceTo(this.entity) <= FOUND_RANGE * FOUND_RANGE) {
                this.found = true;
                Vec3d at = this.entity.getPos();
                LOGGER.info("{} found the hostage at {}", player.getName().getString(), at);
                this.world.playSound(null, at.x, at.y, at.z,
                        ModRegistries.HOSTAGE_FOUND, SoundCategory.NEUTRAL, 1.0F, 1.0F);
                if (this.listener != null) {
                    this.listener.onFound();
                }
                broadcastState();
                return;
            }
        }
    }

    private void rescue(ServerPlayerEntity carrierPlayer) {
        LOGGER.info("{} rescued the hostage", carrierPlayer.getName().getString());
        this.state = State.RESCUED;
        this.found = true;
        this.glowTicks = 0;
        carrierPlayer.setGlowing(false);
        Vec3d at = carrierPlayer.getPos();
        this.world.playSound(null, at.x, at.y, at.z,
                ModRegistries.EXTRACTION, SoundCategory.PLAYERS, 1.0F, 1.0F);
        if (this.listener != null) {
            this.listener.onRescued(carrierPlayer.getUuid());
        }
        broadcastState();
    }

    /** The carrying state the HUD needs: who has it and what is left to run. */
    private void broadcastState() {
        String carrierName = null;
        if (this.carrier != null) {
            ServerPlayerEntity carrierPlayer = this.roster.player(this.carrier);
            carrierName = carrierPlayer == null ? null : carrierPlayer.getName().getString();
        }
        ObjectiveStateS2CPacket packet = new ObjectiveStateS2CPacket(
                this.state.name(), carrierName, distanceToExtraction(), this.found);
        for (ServerPlayerEntity player : this.roster.players()) {
            PacketHandler.send(player, packet);
        }
    }

    private int distanceToExtraction() {
        if (this.state != State.TAKEN || this.carrier == null || this.arena.extraction() == null) {
            return -1;
        }
        ServerPlayerEntity carrierPlayer = this.roster.player(this.carrier);
        if (carrierPlayer == null) {
            return -1;
        }
        ArenaPoint extraction = this.arena.extraction();
        return (int) Math.round(carrierPlayer.getPos().distanceTo(Vec3d.ofCenter(
                new BlockPos(extraction.x(), extraction.y(), extraction.z()))));
    }

    private boolean insideExtraction(ServerPlayerEntity player) {
        ArenaPoint point = this.arena.extraction();
        if (point == null) {
            return false;
        }
        double dx = player.getX() - (point.x() + 0.5D);
        double dz = player.getZ() - (point.z() + 0.5D);
        if (Math.abs(player.getY() - point.y()) > 2.5D) {
            return false;
        }
        if (dx * dx + dz * dz > this.arena.extractionRadius() * this.arena.extractionRadius()) {
            return false;
        }
        // The circle is a floor area, not a column: a carrier on the roof above
        // it, or behind a wall across it, must not rescue.
        Vec3d from = player.getEyePos();
        Vec3d to = new Vec3d(point.x() + 0.5D, from.y, point.z() + 0.5D);
        BlockHitResult hit = this.world.raycast(new RaycastContext(from, to,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private void spawnAt(Vec3d position) {
        discardEntity();
        HostageEntity hostage = ModRegistries.HOSTAGE.create(this.world);
        if (hostage == null) {
            return;
        }
        hostage.refreshPositionAndAngles(position.x, position.y, position.z, 0.0F, 0.0F);
        hostage.setCustomName(Text.literal("Hostage"));
        hostage.setCustomNameVisible(true);
        hostage.setInvulnerable(true);
        hostage.setSilent(true);
        hostage.setAiDisabled(true);
        hostage.setGlowing(true);
        hostage.setBound(true);
        hostage.setHealth(hostage.getMaxHealth());
        this.world.spawnEntity(hostage);
        this.entity = hostage;
    }

    private void discardEntity() {
        if (this.entity != null) {
            this.entity.discard();
            this.entity = null;
        }
    }
}
