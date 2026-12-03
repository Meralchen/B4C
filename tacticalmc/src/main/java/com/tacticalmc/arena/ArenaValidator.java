package com.tacticalmc.arena;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import com.tacticalmc.match.Team;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Proves an arena can actually be played before it is marked ready: every
 * authored point stands on a solid floor with two free blocks, every point sits
 * inside the border, and a walking route exists from the attackers' spawn to
 * the hostage and from the hostage to the extraction.
 *
 * <p>This is deliberately a server-world check. A point that looks fine in the
 * JSON can be buried in a snowdrift, floating over a drop, or sealed behind a
 * wall; only the loaded world can tell.
 */
public final class ArenaValidator {
    /** How far from the straight line between two points the walk may wander. */
    private static final int SEARCH_RADIUS = 64;
    /** Vertical room around the points that the walk may use. */
    private static final int SEARCH_HEIGHT = 24;
    /** Safety cap so one bad arena cannot stall the server boot. */
    private static final int MAX_VISITED = 150_000;
    /** An extraction circle wider than this is a design error, not a circle. */
    private static final double MAX_EXTRACTION_RADIUS = 16.0D;
    /** A rescue needs some distance to be a round, not a handshake. */
    private static final double MIN_HOSTAGE_SPAWN_DISTANCE = 4.0D;
    private static final double MIN_RESCUE_DISTANCE = 8.0D;

    private ArenaValidator() {
    }

    /**
     * All the reasons this arena is not playable in {@code world}; empty when it
     * is. The messages name the point and the concrete problem so an operator
     * can fix the JSON without guessing.
     */
    public static List<String> validate(ServerWorld world, Arena arena) {
        List<String> issues = new ArrayList<>();
        if (world == null) {
            issues.add("the world is not loaded");
            return issues;
        }
        if (arena.center() == null) {
            issues.add("no arena centre");
        }
        if (arena.extractionRadius() <= 0.0D || arena.extractionRadius() > MAX_EXTRACTION_RADIUS) {
            issues.add("extraction radius " + arena.extractionRadius()
                    + " is outside 0.." + (int) MAX_EXTRACTION_RADIUS);
        }

        List<ArenaPoint> alphas = arena.spawns(Team.ALPHA);
        List<ArenaPoint> bravos = arena.spawns(Team.BRAVO);
        for (int i = 0; i < alphas.size(); i++) {
            addStandIssue(issues, world, "attacker spawn " + (i + 1), alphas.get(i));
        }
        for (int i = 0; i < bravos.size(); i++) {
            addStandIssue(issues, world, "defender spawn " + (i + 1), bravos.get(i));
        }
        addStandIssue(issues, world, "hostage", arena.hostage());
        addStandIssue(issues, world, "extraction", arena.extraction());

        for (ArenaPoint point : points(arena)) {
            if (point != null && arena.center() != null && arena.borderRadius() > 0.0D) {
                double distance = Math.hypot(point.x() - arena.center().x(),
                        point.z() - arena.center().z());
                if (distance + 2.0D > arena.borderRadius()) {
                    issues.add(describe(point) + " is outside the "
                            + (int) arena.borderRadius() + "-block border");
                }
            }
        }

        if (arena.hostage() != null && !alphas.isEmpty()) {
            ArenaPoint spawn = alphas.get(0);
            if (standable(world, spawn) && standable(world, arena.hostage())) {
                if (spawn.distance(arena.hostage()) < MIN_HOSTAGE_SPAWN_DISTANCE) {
                    issues.add("the hostage is within " + (int) MIN_HOSTAGE_SPAWN_DISTANCE
                            + " blocks of attacker spawn 1");
                } else if (!reachable(world, spawn, arena.hostage())) {
                    issues.add(describe(arena.hostage())
                            + " is not reachable on foot from attacker spawn 1 " + describe(spawn));
                }
            }
        }
        if (arena.hostage() != null && arena.extraction() != null
                && standable(world, arena.hostage()) && standable(world, arena.extraction())) {
            if (arena.hostage().distance(arena.extraction()) < MIN_RESCUE_DISTANCE) {
                issues.add("the extraction is within " + (int) MIN_RESCUE_DISTANCE
                        + " blocks of the hostage");
            } else if (!reachable(world, arena.hostage(), arena.extraction())) {
                issues.add(describe(arena.extraction())
                        + " is not reachable on foot from the hostage " + describe(arena.hostage()));
            }
        }
        return issues;
    }

    /** The points a round needs, for the border check. */
    private static List<ArenaPoint> points(Arena arena) {
        List<ArenaPoint> points = new ArrayList<>(arena.spawns(Team.ALPHA));
        points.addAll(arena.spawns(Team.BRAVO));
        points.add(arena.hostage());
        points.add(arena.extraction());
        points.add(arena.podium());
        return points;
    }

    private static void addStandIssue(List<String> issues, ServerWorld world,
                                      String label, ArenaPoint point) {
        if (point == null) {
            issues.add(label + " is missing");
            return;
        }
        String reason = standProblem(world, point);
        if (reason != null) {
            issues.add(label + " " + describe(point) + " is not standable: " + reason);
        }
    }

    private static String describe(ArenaPoint point) {
        return "(" + point.x() + "," + point.y() + "," + point.z() + ")";
    }

    /** Why a player cannot stand at {@code point}, or null when they can. */
    public static String standProblem(ServerWorld world, ArenaPoint point) {
        BlockPos feet = new BlockPos(point.x(), point.y(), point.z());
        return standProblem(world, feet);
    }

    private static String standProblem(ServerWorld world, BlockPos feet) {
        BlockPos below = feet.down();
        BlockState floor = world.getBlockState(below);
        if (floor.getCollisionShape(world, below).isEmpty()) {
            return "no solid block below";
        }
        if (!floor.getFluidState().isEmpty()) {
            return "it stands on a liquid";
        }
        if (isDangerous(floor)) {
            return "the floor block " + floor.getBlock() + " hurts";
        }
        for (BlockPos pos : new BlockPos[]{feet, feet.up()}) {
            BlockState state = world.getBlockState(pos);
            if (!state.getCollisionShape(world, pos).isEmpty()) {
                return "the block at " + (pos.getY() == feet.getY() ? "the feet" : "the head")
                        + " has collision";
            }
            if (!state.getFluidState().isEmpty()) {
                return "it is inside a liquid";
            }
        }
        return null;
    }

    private static boolean standable(ServerWorld world, ArenaPoint point) {
        return point != null && standProblem(world, point) == null;
    }

    private static boolean isDangerous(BlockState state) {
        return state.isOf(Blocks.LAVA) || state.isOf(Blocks.MAGMA_BLOCK)
                || state.isOf(Blocks.CACTUS) || state.isOf(Blocks.FIRE)
                || state.isOf(Blocks.SOUL_FIRE) || state.isOf(Blocks.CAMPFIRE)
                || state.isOf(Blocks.SOUL_CAMPFIRE);
    }

    /**
     * Every standable position the same walk rules can reach from {@code start},
     * bounded to {@code radius} blocks around it. The fit uses this to move an
     * arena onto one connected floor instead of guessing a Y that happens to be
     * standable but walled off from the objective.
     */
    public static List<ArenaPoint> reachablePositions(ServerWorld world, ArenaPoint start, int radius) {
        List<ArenaPoint> positions = new ArrayList<>();
        if (world == null || start == null) {
            return positions;
        }
        BlockPos root = new BlockPos(start.x(), start.y(), start.z());
        if (standProblem(world, root) != null) {
            return positions;
        }
        int minX = root.getX() - radius;
        int maxX = root.getX() + radius;
        int minZ = root.getZ() - radius;
        int maxZ = root.getZ() + radius;
        int minY = Math.max(world.getBottomY(), root.getY() - SEARCH_HEIGHT);
        int maxY = Math.min(world.getTopY() - 1, root.getY() + SEARCH_HEIGHT);
        Set<Long> seen = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        seen.add(root.asLong());
        queue.add(root);
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty() && seen.size() <= MAX_VISITED) {
            BlockPos pos = queue.poll();
            positions.add(new ArenaPoint(pos.getX(), pos.getY(), pos.getZ()));
            for (int[] direction : directions) {
                int dx = direction[0];
                int dz = direction[1];
                enqueue(world, pos.add(dx, 0, dz), seen, queue, minX, maxX, minY, maxY, minZ, maxZ);
                enqueue(world, pos.add(dx, 1, dz), seen, queue, minX, maxX, minY, maxY, minZ, maxZ);
                for (int drop = 1; drop <= 3; drop++) {
                    BlockPos down = pos.add(dx, -drop, dz);
                    if (!within(down, minX, maxX, minY, maxY, minZ, maxZ)
                            || standProblem(world, down) != null) {
                        break;
                    }
                    enqueue(world, down, seen, queue, minX, maxX, minY, maxY, minZ, maxZ);
                }
            }
        }
        return positions;
    }

    /**
     * A bounded breadth-first walk over standable feet positions: one block up
     * is a step, one to three blocks down is a drop, the same level is a walk.
     * This is the rule a player actually moves by, so a route it finds can be
     * run; it does not try to be a full pathfinder with doors and ladders.
     */
    static boolean reachable(ServerWorld world, ArenaPoint from, ArenaPoint to) {
        BlockPos start = new BlockPos(from.x(), from.y(), from.z());
        BlockPos goal = new BlockPos(to.x(), to.y(), to.z());
        if (standProblem(world, start) != null || standProblem(world, goal) != null) {
            return false;
        }
        int minX = Math.min(start.getX(), goal.getX()) - SEARCH_RADIUS;
        int maxX = Math.max(start.getX(), goal.getX()) + SEARCH_RADIUS;
        int minZ = Math.min(start.getZ(), goal.getZ()) - SEARCH_RADIUS;
        int maxZ = Math.max(start.getZ(), goal.getZ()) + SEARCH_RADIUS;
        int minY = Math.max(world.getBottomY(),
                Math.min(start.getY(), goal.getY()) - SEARCH_HEIGHT);
        int maxY = Math.min(world.getTopY() - 1,
                Math.max(start.getY(), goal.getY()) + SEARCH_HEIGHT);

        Set<Long> seen = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        seen.add(start.asLong());
        queue.add(start);
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty() && seen.size() <= MAX_VISITED) {
            BlockPos pos = queue.poll();
            if (pos.equals(goal)) {
                return true;
            }
            for (int[] direction : directions) {
                int dx = direction[0];
                int dz = direction[1];
                BlockPos same = pos.add(dx, 0, dz);
                enqueue(world, same, seen, queue, minX, maxX, minY, maxY, minZ, maxZ);
                BlockPos up = pos.add(dx, 1, dz);
                enqueue(world, up, seen, queue, minX, maxX, minY, maxY, minZ, maxZ);
                for (int drop = 1; drop <= 3; drop++) {
                    BlockPos down = pos.add(dx, -drop, dz);
                    if (!within(down, minX, maxX, minY, maxY, minZ, maxZ)
                            || standProblem(world, down) != null) {
                        break;
                    }
                    enqueue(world, down, seen, queue, minX, maxX, minY, maxY, minZ, maxZ);
                }
            }
        }
        return false;
    }

    private static void enqueue(ServerWorld world, BlockPos pos, Set<Long> seen,
                                Queue<BlockPos> queue, int minX, int maxX, int minY,
                                int maxY, int minZ, int maxZ) {
        if (!within(pos, minX, maxX, minY, maxY, minZ, maxZ)) {
            return;
        }
        if (standProblem(world, pos) != null) {
            return;
        }
        if (seen.add(pos.asLong())) {
            queue.add(pos);
        }
    }

    private static boolean within(BlockPos pos, int minX, int maxX, int minY,
                                  int maxY, int minZ, int maxZ) {
        return pos.getX() >= minX && pos.getX() <= maxX
                && pos.getY() >= minY && pos.getY() <= maxY
                && pos.getZ() >= minZ && pos.getZ() <= maxZ;
    }
}
