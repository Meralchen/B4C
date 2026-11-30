package com.fpscraft.game;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Builds the procedural Chalet: 44x28 snow yard, stone-brick and glass perimeter,
 * spruce-roofed 11x9 oak hostage cabin in the middle, blue spawn pads south, red
 * north, a lime extraction pad east and a quartz podium south.
 */
public final class ArenaBuilder {
    public static final int HALF_X = 22;
    public static final int HALF_Z = 14;

    public static Arena build(ServerWorld world, BlockPos origin) {
        Arena arena = new Arena();
        int y = origin.getY();
        BlockPos center = new BlockPos(origin.getX(), y, origin.getZ());
        arena.center = center;
        arena.floorY = y;

        // Clear the volume and lay the snow yard.
        for (int dx = -HALF_X; dx <= HALF_X; dx++) {
            for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
                for (int dy = 0; dy <= 9; dy++) {
                    set(world, center.add(dx, dy, dz), Blocks.AIR);
                }
                set(world, center.add(dx, -1, dz), Blocks.SNOW_BLOCK);
            }
        }

        // Perimeter: two rows of stone bricks, a glass band, a stone cap.
        for (int dx = -HALF_X; dx <= HALF_X; dx++) {
            for (int dz : new int[]{-HALF_Z, HALF_Z}) {
                set(world, center.add(dx, 0, dz), Blocks.STONE_BRICKS);
                set(world, center.add(dx, 1, dz), Blocks.STONE_BRICKS);
                set(world, center.add(dx, 2, dz), dx % 3 == 0 ? Blocks.STONE_BRICKS : Blocks.GLASS);
                set(world, center.add(dx, 3, dz), Blocks.STONE_BRICKS);
            }
        }
        for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
            for (int dx : new int[]{-HALF_X, HALF_X}) {
                set(world, center.add(dx, 0, dz), Blocks.STONE_BRICKS);
                set(world, center.add(dx, 1, dz), Blocks.STONE_BRICKS);
                set(world, center.add(dx, 2, dz), dz % 3 == 0 ? Blocks.STONE_BRICKS : Blocks.GLASS);
                set(world, center.add(dx, 3, dz), Blocks.STONE_BRICKS);
            }
        }

        // Hostage cabin: 11 x 9 oak planks, spruce roof, one door north and south.
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean wall = Math.abs(dx) == 5 || Math.abs(dz) == 4;
                set(world, center.add(dx, 0, dz), Blocks.SPRUCE_PLANKS); // cabin floor
                if (wall) {
                    boolean door = Math.abs(dx) <= 1 && Math.abs(dz) == 4;
                    boolean window = Math.abs(dx) == 5 && Math.abs(dz) == 0;
                    if (door) {
                        set(world, center.add(dx, 1, dz), Blocks.AIR);
                        set(world, center.add(dx, 2, dz), Blocks.AIR);
                        set(world, center.add(dx, 3, dz), Blocks.OAK_PLANKS);
                    } else if (window) {
                        set(world, center.add(dx, 1, dz), Blocks.OAK_PLANKS);
                        set(world, center.add(dx, 2, dz), Blocks.GLASS);
                        set(world, center.add(dx, 3, dz), Blocks.OAK_PLANKS);
                    } else {
                        for (int dy = 1; dy <= 3; dy++) set(world, center.add(dx, dy, dz), Blocks.OAK_PLANKS);
                    }
                }
                // spruce roof with a raised ridge
                set(world, center.add(dx, 4, dz), Blocks.SPRUCE_PLANKS);
            }
        }
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.abs(dx) <= 2) set(world, center.add(dx, 5, dz), Blocks.SPRUCE_SLAB);
            }
        }
        for (int dz = -4; dz <= 4; dz += 4) {
            for (int dx = -5; dx <= 5; dx += 5) {
                set(world, center.add(dx, 4, dz), Blocks.SPRUCE_LOG);
            }
        }

        // Blue spawn pads, south.
        for (int i = 0; i < 6; i++) {
            BlockPos p = center.add(-5 + i * 2, 0, 11);
            set(world, p, Blocks.BLUE_CONCRETE);
            set(world, p.up(), Blocks.AIR);
            set(world, p.up(2), Blocks.AIR);
            arena.alphaSpawns.add(p.up());
        }
        // Red spawn pads, north.
        for (int i = 0; i < 6; i++) {
            BlockPos p = center.add(-5 + i * 2, 0, -11);
            set(world, p, Blocks.RED_CONCRETE);
            set(world, p.up(), Blocks.AIR);
            set(world, p.up(2), Blocks.AIR);
            arena.bravoSpawns.add(p.up());
        }

        // Lime extraction pad, east: a 3.5 block circle.
        BlockPos extraction = center.add(17, 0, 0);
        arena.extraction = extraction;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= arena.extractionRadius) {
                    set(world, extraction.add(dx, 0, dz), d > arena.extractionRadius - 0.9
                            ? Blocks.LIME_TERRACOTTA : Blocks.LIME_CONCRETE);
                }
            }
        }
        for (int[] corner : new int[][]{{-4, -4}, {-4, 4}, {4, -4}, {4, 4}}) {
            set(world, extraction.add(corner[0], 1, corner[1]), Blocks.LIME_STAINED_GLASS);
            set(world, extraction.add(corner[0], 2, corner[1]), Blocks.LIME_STAINED_GLASS);
        }

        // Quartz podium south, outside the yard.
        BlockPos podium = center.add(0, 0, 18);
        arena.podium = podium;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(world, podium.add(dx, 0, dz), Blocks.QUARTZ_BLOCK);
                set(world, podium.add(dx, 1, dz), Blocks.QUARTZ_SLAB);
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            set(world, podium.add(dx, 0, 2), Blocks.QUARTZ_STAIRS);
        }

        // Lanterns so the yard is readable at night.
        for (int[] p : new int[][]{{-20, -12}, {-20, 12}, {20, -12}, {20, 12}, {0, -13}, {0, 13}}) {
            set(world, center.add(p[0], 4, p[1]), Blocks.SEA_LANTERN);
        }

        arena.hostage = center.add(0, 1, 0);
        return arena;
    }

    private static void set(ServerWorld world, BlockPos pos, net.minecraft.block.Block block) {
        world.setBlockState(pos, block.getDefaultState(), Block.NOTIFY_ALL);
    }

    private ArenaBuilder() {
    }
}
