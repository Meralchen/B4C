package com.tacticalmc.arena;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One arena built in a world, plus everything needed to put it back between
 * rounds.
 *
 * <p>A procedural arena snapshots the yard before it builds and {@link #reset()}
 * restores that snapshot and rebuilds the yard. An authored arena is part of the
 * loaded map, so instead of a snapshot it keeps a damage journal: while a match
 * is running every block change inside the arena's square border records the
 * state that was there before, and {@link #reset()} puts exactly those blocks
 * back. Damage anywhere inside the border is covered - corners included - a round
 * that changed nothing costs nothing, and the map on disk is never written to.
 *
 * <p>The journal is fed by {@code WorldMixin}, which asks
 * {@link #journalTarget()} for the instance that is currently running; outside a
 * match the target is null and the mixin is a single null check. Changes in any
 * other world are ignored, so digging in the Nether can never be replayed into
 * the arena.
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
    private final boolean procedural;

    /** The instance a running match's block changes belong to, or null. */
    private static ArenaInstance journalTarget;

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
     * Nothing is captured up front: the damage journal fills in as the match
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

    /** The half-width of the authored play area: the map's border, or 64. */
    private static int damageRadius(Arena arena) {
        int radius = (int) Math.ceil(arena.borderRadius());
        if (radius <= 0) {
            radius = 64;
        }
        return Math.max(AUTHORED_MIN_RADIUS, Math.min(AUTHORED_MAX_RADIUS, radius));
    }

    /**
     * Arms or disarms the journal. {@code MatchService} owns this: it is armed
     * when the match starts and disarmed when it stops, so the arena's own reset
     * and rebuild are never recorded.
     */
    public void journal(boolean enabled) {
        if (enabled && journalTarget != this) {
            journalTarget = this;
            LOGGER.info("Damage journal armed for {}", this.arena.id());
        } else if (!enabled && journalTarget == this) {
            journalTarget = null;
        }
    }

    /** The instance currently recording damage, or null between matches. */
    public static ArenaInstance journalTarget() {
        return journalTarget;
    }

    /**
     * Records the state a block had before a change, for the first change only.
     * Called from the world mixin, so this must stay cheap and never throw; a
     * change in another world or outside the border is ignored.
     */
    public void recordChange(World changed, BlockPos pos, BlockState previous) {
        if (changed != this.world || pos == null || previous == null) {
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

    public ServerWorld world() {
        return this.world;
    }

    public BlockPos origin() {
        return this.origin;
    }

    public Arena arena() {
        return this.arena;
    }

    /** True for positions inside the yard the procedural builder raises. */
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

    /**
     * True for positions a match may damage and the journal has to cover. The
     * world border is square, so this is a square too: a circular test would leave
     * the four corner wedges unrestored.
     */
    private boolean inDamageZone(BlockPos pos) {
        if (this.procedural) {
            return this.inside(pos);
        }
        ArenaPoint center = this.arena.center();
        int dx = pos.getX() - center.x();
        int dz = pos.getZ() - center.z();
        int dy = pos.getY() - center.y();
        int radius = damageRadius(this.arena);
        return Math.abs(dx) <= radius && Math.abs(dz) <= radius
                && dy >= -AUTHORED_DOWN && dy <= AUTHORED_UP;
    }

    /**
     * Puts the map back: the journal is replayed, and a procedural arena
     * additionally restores its pre-build snapshot and rebuilds the yard.
     */
    public void reset() {
        boolean wanted = journalTarget == this;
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
