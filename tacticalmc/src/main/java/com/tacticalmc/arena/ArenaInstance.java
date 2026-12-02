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
 * rounds: the block states that were there before the build, the yard bounds,
 * and the plank barricades players raised during the round.
 *
 * <p>{@link #reset()} restores that snapshot and rebuilds the arena, so a wall
 * someone shot out, a hole someone dug and a plank barricade someone placed all
 * disappear together; the round controller (Task 15) calls it on entering the
 * loadout of the next round.
 *
 * <p>Barricades are oak planks placed by the kit's plank stack: only empty
 * blocks inside the yard are accepted, and {@link #breakBarricade(BlockPos)}
 * refuses anything the instance did not place, so a stray call can never punch
 * a hole in the map.
 */
public final class ArenaInstance {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacticalmc-arena");

    private final ServerWorld world;
    private final BlockPos origin;
    private final Arena arena;
    private final Map<BlockPos, BlockState> snapshot;
    private final List<BlockPos> barricades = new ArrayList<>();
    private final boolean procedural;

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

    /** Wraps an authored arena whose terrain is already part of the loaded world. */
    public static ArenaInstance authored(ServerWorld world, Arena arena) {
        if (world == null || arena == null) {
            throw new IllegalArgumentException("world and arena are required");
        }
        BlockPos base = ArenaBuilder.pos(arena.center());
        LOGGER.info("Using authored arena {} in {} at {}", arena.id(),
                world.getRegistryKey().getValue(), base.toShortString());
        return new ArenaInstance(world, base, arena, Map.of(), false);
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
     * Puts the world back the way it was before the build, then rebuilds the
     * arena, dropping every barricade from the round that just ended.
     */
    public void reset() {
        if (!this.procedural) {
            this.barricades.clear();
            LOGGER.info("Authored arena {} left untouched (its terrain is the map)", this.arena.id());
            return;
        }
        int restored = 0;
        for (Map.Entry<BlockPos, BlockState> entry : this.snapshot.entrySet()) {
            if (!this.world.getBlockState(entry.getKey()).equals(entry.getValue())) {
                this.world.setBlockState(entry.getKey(), entry.getValue(), Block.NOTIFY_ALL);
                restored++;
            }
        }
        ArenaBuilder.build(this.world, this.origin, this.arena.id());
        this.barricades.clear();
        LOGGER.info("Reset arena {}: {} blocks restored, arena rebuilt", this.arena.id(), restored);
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
