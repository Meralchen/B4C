package com.tacticalmc.arena;

/**
 * One point of an arena, in absolute world block coordinates. Kept free of
 * {@code BlockPos} so arenas and their JSON can be handled off the game thread;
 * callers convert with {@code new BlockPos(point.x(), point.y(), point.z())}.
 */
public record ArenaPoint(int x, int y, int z) {
    public ArenaPoint offset(int dx, int dy, int dz) {
        return new ArenaPoint(this.x + dx, this.y + dy, this.z + dz);
    }

    /** Straight-line distance in blocks, used by the extraction-radius check. */
    public double distance(ArenaPoint other) {
        if (other == null) {
            return Double.MAX_VALUE;
        }
        double dx = this.x - other.x;
        double dy = this.y - other.y;
        double dz = this.z - other.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** True when {@code other} is within {@code radius} blocks of this point. */
    public boolean within(ArenaPoint other, double radius) {
        return distance(other) <= radius;
    }
}
