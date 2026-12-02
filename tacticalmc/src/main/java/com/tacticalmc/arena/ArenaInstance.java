package com.tacticalmc.arena;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One arena built in a world, plus everything needed to put it back between
 * rounds.
 *
 * <p>A procedural arena snapshots the yard before it builds and {@link #reset()}
 * restores that snapshot and rebuilds the yard. An authored arena is part of the
 * loaded map, so instead of a snapshot it keeps a damage journal: while a round
 * is live every block change inside the arena's play area records the state that
 * was there before, and {@link #reset()} puts exactly those blocks back. Damage
 * anywhere in the border is covered, a round that changed nothing costs nothing,
 * and the map on disk is never written to.
 *
 * <p>The journal is fed by {@code WorldMixin}, which asks
 * {@link #journalTarget()} for the instance that is currently live; outside a
 * live round the target is null and the mixin is a single null check.
 *
 * <p>Barricades are oak planks placed from the old plank stack: only empty blocks
 * inside the yard are accepted, and {@link #breakBarricade(BlockPos)} refuses
 * anything the instance did not place, so a stray call can never punch a hole in
 * the map. No kit hands out planks any more, so nothing calls these in a match.
 */
public final class ArenaInstance {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-arena");

    /** Smallest and largest play area the authored journal covers, in blocks. */
    private static final int AUTHORED_MIN_RADIUS = 16;
    private static final int AUTHORED_MAX_RADIUS = 256;
    /** Vertical reach of the journal around the arena centre. */
    private static final int AUTHORED_DOWN = 24;
    private static final int AUTHORED_UP = 48;

    private final ServerWorld world;
    private final BlockPos origin;
    private final Arena arena;
    private final Map<BlockPos, BlockState> snapshot;
    private final Map<BlockPos, BlockState> damaged = new LinkedHashMap<>();
    private final List<BlockPos> barricades = new ArrayList<>();
    private final boolean procedural;

    /** The instance a match's block changes belong to, or null. */
    private static ArenaInstance journalTarget;
    /** Whether this instance should be recording, kept across its own reset. */
    private boolean journalWanted;

    private ArenaInstance(ServerWorld world, BlockPos origin, Arena arena, Map<BlockPos, BlockState> snapshot,
                          boolean procedural) {
        this.world = world;
        this.origin = origin;
        this.arena = arena;
        this.snapshot = snapshot;
        this.procedural = procedural;
    }

    /** Captures the volume, then builds the arena into it. */
    public static ArenaInstance build(ServerWorld world, BlockPos origin, String mapId) {
        if (world == null || origin == null) {
            throw new IllegalArgumentException("world and origin are required");
        }
        BlockPos base = origin.toImmutable();
        Map<BlockPos, BlockState> snapshot = capture(world, base);
        Arena arena = ArenaBuilder.build(world, base, mapId);
        LOGGER.info("Built arena {} at {} ({} blocks captured for reset)",
                arena.id(), base.toShortString(), snapshot.size());
        return new ArenaInstance(world, base, arena, snapshot, true);
    }

    /**
     * Wraps an authored arena whose terrain is already part of the loaded world.
     * Nothing is captured up front: the damage journal fills in as the round
     * changes blocks, so the whole play area is covered without a large snapshot.
     */
    public static ArenaInstance authored(ServerWorld world, Arena arena) {
        if (world == null || arena == null) {
            throw new IllegalArgumentException("world and arena are required");
        }
        BlockPos base = ArenaBuilder.pos(arena.center());
        LOGGER.info("Using authored arena {} in {} at {} (damage journal, radius {})",
                arena.id(), world.getRegistryKey().getValue(), base.toShortString(), damageRadius(arena));
        return new ArenaInstance(world, base, arena, Map.of(), false);
    }

    /** The radius of the authored play area: the map's border, or its points. */
    private static int damageRadius(Arena arena) {
        int radius = (int) Math.ceil(arena.borderRadius());
        if (radius <= 0) {
            radius = 64;
        }
        return Math.max(AUTHORED_MIN_RADIUS, Math.min(AUTHORED_MAX_RADIUS, radius));
    }

    /**
     * Arms or disarms the journal. The round controller owns this: it is armed
     * when the round goes live and disarmed when the round ends, so the arena's
     * own reset and build never record themselves.
     */
    public void journal(boolean enabled) {
        this.journalWanted = enabled;
        if (enabled && journalTarget != this) {
            journalTarget = this;
            LOGGER.info("Damage journal armed for {}", this.arena.id());
        } else if (!enabled && journalTarget == this) {
            journalTarget = null;
        }
    }

    /** The instance currently recording damage, or null outside a live round. */
    public static ArenaInstance journalTarget() {
        return journalTarget;
    }

    /**
     * Records the state a block had before a change, for the first change only.
     * Called from the world mixin, so this must stay cheap and never throw.
     */
    public void recordChange(BlockPos pos, BlockState previous) {
        if (pos == null || previous == null) {
            return;
        }
        if (!inDamageZone(pos)) {
            return;
        }
        if (this.damaged.isEmpty()) {
            LOGGER.info("Damage journal recording {} at {}", this.arena.id(), pos.toShortString());
        }
        this.damaged.putIfAbsent(pos.toImmutable(), previous);
    }

    /** True while this instance is the one recording block changes. */
    public boolean journaling() {
        return journalTarget == this;
    }

    public ServerWorld world() {
        return this.world;
    }

    public BlockPos origin() {
        return this.origin;
    }

    public Arena arena() {
        return this.arena;
    }

    /** True for positions inside the yard where a barricade may be placed. */
    public boolean inside(BlockPos pos) {
        if (pos == null) {
            return false;
        }
        int dx = pos.getX() - this.origin.getX();
        int dy = pos.getY() - this.origin.getY();
        int dz = pos.getZ() - this.origin.getZ();
        return Math.abs(dx) <= ArenaBuilder.HALF_X - 1
                && Math.abs(dz) <= ArenaBuilder.HALF_Z - 1
                && dy >= 0 && dy <= ArenaBuilder.HEIGHT;
    }

    /** True for positions a live round may damage and the journal has to cover. */
    private boolean inDamageZone(BlockPos pos) {
        if (this.procedural) {
            return this.inside(pos);
        }
        ArenaPoint center = this.arena.center();
        int dx = pos.getX() - center.x();
        int dz = pos.getZ() - center.z();
        int dy = pos.getY() - center.y();
        int radius = damageRadius(this.arena);
        return dx * dx + dz * dz <= radius * radius
                && dy >= -AUTHORED_DOWN && dy <= AUTHORED_UP;
    }

    public boolean isBarricade(BlockPos pos) {
        return pos != null && this.barricades.contains(pos.toImmutable());
    }

    /**
     * Places an oak-plank barricade in an empty block inside the yard.
     *
     * @return true when the barricade was placed and is now tracked
     */
    public boolean placeBarricade(BlockPos pos) {
        if (!inside(pos)) {
            return false;
        }
        BlockPos target = pos.toImmutable();
        if (!this.world.getBlockState(target).isAir()) {
            return false;
        }
        this.world.setBlockState(target, Blocks.OAK_PLANKS.getDefaultState(), Block.NOTIFY_ALL);
        if (!this.barricades.contains(target)) {
            this.barricades.add(target);
        }
        return true;
    }

    /**
     * Removes a tracked barricade, for example when a bullet reaches it.
     *
     * @return true when {@code pos} was a barricade and is now air
     */
    public boolean breakBarricade(BlockPos pos) {
        if (pos == null) {
            return false;
        }
        BlockPos target = pos.toImmutable();
        if (!this.barricades.remove(target)) {
            return false;
        }
        this.world.setBlockState(target, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        return true;
    }

    public List<BlockPos> barricades() {
        return List.copyOf(this.barricades);
    }

    public int barricadeCount() {
        return this.barricades.size();
    }

    /**
     * Puts the map back: the journal is replayed for an authored arena, and a
     * procedural arena additionally restores its pre-build snapshot and rebuilds
     * the yard. Every barricade from the round is dropped too.
     */
    public void reset() {
        boolean wanted = this.journalWanted;
        this.journal(false);
        int restored = 0;
        for (Map.Entry<BlockPos, BlockState> entry : this.damaged.entrySet()) {
            if (!this.world.getBlockState(entry.getKey()).equals(entry.getValue())) {
                this.world.setBlockState(entry.getKey(), entry.getValue(), Block.NOTIFY_ALL);
                restored++;
            }
        }
        this.damaged.clear();
        if (this.procedural) {
            for (Map.Entry<BlockPos, BlockState> entry : this.snapshot.entrySet()) {
                if (!this.world.getBlockState(entry.getKey()).equals(entry.getValue())) {
                    this.world.setBlockState(entry.getKey(), entry.getValue(), Block.NOTIFY_ALL);
                    restored++;
                }
            }
            ArenaBuilder.build(this.world, this.origin, this.arena.id());
        }
        this.barricades.clear();
        LOGGER.info("Reset arena {}: {} blocks restored{}",
                this.arena.id(), restored, this.procedural ? ", arena rebuilt" : "");
        if (wanted) {
            // The match is still running: keep recording the next round.
            this.journal(true);
        }
    }

    /** Copies the pre-build states of the yard, its floor and the podium strip. */
    private static Map<BlockPos, BlockState> capture(ServerWorld world, BlockPos origin) {
        Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        int minX = -ArenaBuilder.HALF_X - ArenaBuilder.SNAPSHOT_MARGIN;
        int maxX = ArenaBuilder.HALF_X + ArenaBuilder.SNAPSHOT_MARGIN;
        int minZ = -ArenaBuilder.HALF_Z - ArenaBuilder.SNAPSHOT_MARGIN;
        int maxZ = ArenaBuilder.PODIUM_Z + 4;
        int minY = -ArenaBuilder.FLOOR_DEPTH - 1;
        int maxY = ArenaBuilder.HEIGHT + 1;
        for (int dx = minX; dx <= maxX; dx++) {
            for (int dz = minZ; dz <= maxZ; dz++) {
                for (int dy = minY; dy <= maxY; dy++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    states.put(pos, world.getBlockState(pos));
                }
            }
        }
        return states;
    }
}
