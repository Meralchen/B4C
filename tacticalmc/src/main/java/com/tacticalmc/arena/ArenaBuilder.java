package com.tacticalmc.arena;

import com.tacticalmc.match.Team;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Builds the procedural arena from {@code docs/01-GAME-SPEC.md}: a 44x28 snow
 * yard with a stone-brick perimeter and glass band, an 11x9 oak hostage cabin
 * with a spruce roof, blue spawn pads south, red north, a lime 3.5-block
 * extraction pad east, a quartz podium south and sea-lantern lighting.
 *
 * <p>Coordinates are relative to {@code origin}, which is the yard's floor level
 * (the layer players stand on: the snow floor is one block below it). The same
 * layout is used for every rotation id until an authored map replaces it; the
 * returned {@link Arena} carries the id and display name from
 * {@link ArenaRegistry}.
 */
public final class ArenaBuilder {
    /** Yard extends this far east and west of the origin. */
    public static final int HALF_X = 22;
    /** Yard extends this far north and south of the origin. */
    public static final int HALF_Z = 14;
    /** Air cleared above the floor for the walls, cabin and roof. */
    public static final int HEIGHT = 9;
    /** Solid floor layer below the origin. */
    public static final int FLOOR_DEPTH = 1;
    /** The podium sits this far south of the origin, outside the yard. */
    public static final int PODIUM_Z = 18;
    /** Extra ring captured around the yard so the reset can restore it exactly. */
    public static final int SNAPSHOT_MARGIN = 1;

    private static final int CABIN_HALF_X = 5;
    private static final int CABIN_HALF_Z = 4;
    private static final int SPAWN_PAD_Z = 11;
    private static final int EXTRACTION_X = 17;

    public static ArenaPoint point(BlockPos pos) {
        return new ArenaPoint(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockPos pos(ArenaPoint point) {
        return new BlockPos(point.x(), point.y(), point.z());
    }

    /** Builds the arena around {@code origin} and returns its points. */
    public static Arena build(ServerWorld world, BlockPos origin) {
        return build(world, origin, ArenaRegistry.DEFAULT_MAP_ID);
    }

    /** Builds the arena around {@code origin}, naming it after {@code mapId}. */
    public static Arena build(ServerWorld world, BlockPos origin, String mapId) {
        String id = ArenaRegistry.normalize(mapId);
        Arena arena = new Arena(id, ArenaRegistry.displayName(id), Arena.MODE_HOSTAGE_RESCUE);
        BlockPos center = origin.toImmutable();
        int floorY = center.getY() - 1;
        arena.center(new ArenaPoint(center.getX(), center.getY(), center.getZ()));

        clearYard(world, center, floorY);
        perimeter(world, center);
        cabin(world, center);
        spawnPads(world, center, arena);
        extractionPad(world, center, arena);
        podium(world, center, arena);
        lanterns(world, center);

        arena.hostage(new ArenaPoint(center.getX(), center.getY() + 1, center.getZ()));
        return arena;
    }

    private static void clearYard(ServerWorld world, BlockPos center, int floorY) {
        for (int dx = -HALF_X; dx <= HALF_X; dx++) {
            for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
                for (int dy = 0; dy <= HEIGHT; dy++) {
                    place(world, center.add(dx, dy, dz), Blocks.AIR);
                }
                place(world, new BlockPos(center.getX() + dx, floorY, center.getZ() + dz), Blocks.SNOW_BLOCK);
            }
        }
    }

    /** Two stone-brick rows, a glass band and a stone cap all the way round. */
    private static void perimeter(ServerWorld world, BlockPos center) {
        for (int dx = -HALF_X; dx <= HALF_X; dx++) {
            for (int dz : new int[]{-HALF_Z, HALF_Z}) {
                place(world, center.add(dx, 0, dz), Blocks.STONE_BRICKS);
                place(world, center.add(dx, 1, dz), Blocks.STONE_BRICKS);
                place(world, center.add(dx, 2, dz), dx % 3 == 0 ? Blocks.STONE_BRICKS : Blocks.GLASS);
                place(world, center.add(dx, 3, dz), Blocks.STONE_BRICKS);
            }
        }
        for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
            for (int dx : new int[]{-HALF_X, HALF_X}) {
                place(world, center.add(dx, 0, dz), Blocks.STONE_BRICKS);
                place(world, center.add(dx, 1, dz), Blocks.STONE_BRICKS);
                place(world, center.add(dx, 2, dz), dz % 3 == 0 ? Blocks.STONE_BRICKS : Blocks.GLASS);
                place(world, center.add(dx, 3, dz), Blocks.STONE_BRICKS);
            }
        }
    }

    /** The 11x9 oak cabin: doors north and south, glass windows east and west, spruce roof. */
    private static void cabin(ServerWorld world, BlockPos center) {
        for (int dx = -CABIN_HALF_X; dx <= CABIN_HALF_X; dx++) {
            for (int dz = -CABIN_HALF_Z; dz <= CABIN_HALF_Z; dz++) {
                place(world, center.add(dx, 0, dz), Blocks.SPRUCE_PLANKS);
                boolean wall = Math.abs(dx) == CABIN_HALF_X || Math.abs(dz) == CABIN_HALF_Z;
                if (wall) {
                    boolean door = Math.abs(dx) <= 1 && Math.abs(dz) == CABIN_HALF_Z;
                    boolean window = Math.abs(dx) == CABIN_HALF_X && dz == 0;
                    if (door) {
                        place(world, center.add(dx, 1, dz), Blocks.AIR);
                        place(world, center.add(dx, 2, dz), Blocks.AIR);
                        place(world, center.add(dx, 3, dz), Blocks.OAK_PLANKS);
                    } else if (window) {
                        place(world, center.add(dx, 1, dz), Blocks.OAK_PLANKS);
                        place(world, center.add(dx, 2, dz), Blocks.GLASS);
                        place(world, center.add(dx, 3, dz), Blocks.OAK_PLANKS);
                    } else {
                        for (int dy = 1; dy <= 3; dy++) {
                            place(world, center.add(dx, dy, dz), Blocks.OAK_PLANKS);
                        }
                    }
                }
                place(world, center.add(dx, 4, dz), Blocks.SPRUCE_PLANKS);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -CABIN_HALF_Z; dz <= CABIN_HALF_Z; dz++) {
                place(world, center.add(dx, 5, dz), Blocks.SPRUCE_SLAB);
            }
        }
        for (int dx : new int[]{-CABIN_HALF_X, CABIN_HALF_X}) {
            for (int dz : new int[]{-CABIN_HALF_Z, CABIN_HALF_Z}) {
                place(world, center.add(dx, 4, dz), Blocks.SPRUCE_LOG);
            }
        }
    }

    private static void spawnPads(ServerWorld world, BlockPos center, Arena arena) {
        for (int index = 0; index < 6; index++) {
            BlockPos alpha = center.add(-5 + index * 2, 0, SPAWN_PAD_Z);
            place(world, alpha, Blocks.BLUE_CONCRETE);
            place(world, alpha.up(), Blocks.AIR);
            place(world, alpha.up(2), Blocks.AIR);
            arena.addSpawn(Team.ALPHA, point(alpha.up()));

            BlockPos bravo = center.add(-5 + index * 2, 0, -SPAWN_PAD_Z);
            place(world, bravo, Blocks.RED_CONCRETE);
            place(world, bravo.up(), Blocks.AIR);
            place(world, bravo.up(2), Blocks.AIR);
            arena.addSpawn(Team.BRAVO, point(bravo.up()));
        }
    }

    /** Lime circle the hostage carrier must stand in, with stained-glass corner posts. */
    private static void extractionPad(ServerWorld world, BlockPos center, Arena arena) {
        BlockPos extraction = center.add(EXTRACTION_X, 0, 0);
        arena.extraction(point(extraction));
        double radius = arena.extractionRadius();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance <= radius) {
                    place(world, extraction.add(dx, 0, dz),
                            distance > radius - 0.9 ? Blocks.LIME_TERRACOTTA : Blocks.LIME_CONCRETE);
                }
            }
        }
        for (int[] corner : new int[][]{{-4, -4}, {-4, 4}, {4, -4}, {4, 4}}) {
            place(world, extraction.add(corner[0], 1, corner[1]), Blocks.LIME_STAINED_GLASS);
            place(world, extraction.add(corner[0], 2, corner[1]), Blocks.LIME_STAINED_GLASS);
        }
    }

    /** Quartz podium south of the yard, with stairs up to it. */
    private static void podium(ServerWorld world, BlockPos center, Arena arena) {
        BlockPos podium = center.add(0, 0, PODIUM_Z);
        arena.podium(point(podium));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                place(world, podium.add(dx, 0, dz), Blocks.QUARTZ_BLOCK);
                place(world, podium.add(dx, 1, dz), Blocks.QUARTZ_SLAB);
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            place(world, podium.add(dx, 0, 2), Blocks.QUARTZ_STAIRS);
        }
    }

    private static void lanterns(ServerWorld world, BlockPos center) {
        for (int[] spot : new int[][]{{-20, -12}, {-20, 12}, {20, -12}, {20, 12}, {0, -13}, {0, 13}}) {
            place(world, center.add(spot[0], 4, spot[1]), Blocks.SEA_LANTERN);
        }
    }

    private static void place(ServerWorld world, BlockPos pos, Block block) {
        BlockState state = block.getDefaultState();
        if (!world.getBlockState(pos).equals(state)) {
            world.setBlockState(pos, state, Block.NOTIFY_ALL);
        }
    }

    private ArenaBuilder() {
    }
}
