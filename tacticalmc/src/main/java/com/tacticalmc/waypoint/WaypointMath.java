package com.tacticalmc.waypoint;

import net.minecraft.util.math.Vec3d;

/**
 * The maths behind the HUD's world markers: turning a world offset into camera
 * space, projecting it onto the screen with the camera's field of view, keeping
 * an off-screen marker on the edge of the view and writing its range.
 *
 * <p>Pure and free of client classes, so the marker geometry is checkable on a
 * server (a display cannot be opened here). The convention is the usual camera
 * space: +X right, +Y up, <b>−Z forward</b>, which is what {@link #project}
 * expects.
 */
public final class WaypointMath {
    /** A marker on the screen, with the straight-line range to it in blocks. */
    public record ScreenPoint(float x, float y, int blocks, boolean onScreen) {
    }

    /** Below this much forward depth a point is treated as behind the camera. */
    public static final double NEAR_PLANE = 1.0E-4;
    /** Field of view used before any frame's projection has been read. */
    public static final double DEFAULT_FOV = 70.0;

    /**
     * The vertical field of view a perspective projection was built with, from
     * its {@code m11} term ({@code 1 / tan(fov / 2)}). The camera's projection
     * already carries the sprint and aim multipliers, so this is the angle the
     * frame was actually drawn with rather than the FOV setting.
     *
     * @return the angle in degrees, or {@link #DEFAULT_FOV} for a degenerate term
     */
    public static double fovFromProjection(double m11) {
        if (!Double.isFinite(m11) || m11 <= 0.0) {
            return DEFAULT_FOV;
        }
        double degrees = Math.toDegrees(2.0 * Math.atan(1.0 / m11));
        return degrees > 1.0 && degrees < 179.0 ? degrees : DEFAULT_FOV;
    }

    /**
     * Rotates a world-space offset into camera space for the given look angles.
     * A camera looking straight down or up has no meaningful right vector, so
     * the world X axis is used instead of a zero cross product.
     */
    public static Vec3d toCameraSpace(Vec3d relative, float yawDegrees, float pitchDegrees) {
        if (relative == null) {
            throw new IllegalArgumentException("relative offset is required");
        }
        Vec3d forward = Vec3d.fromPolar(pitchDegrees, yawDegrees);
        Vec3d right = forward.crossProduct(new Vec3d(0.0, 1.0, 0.0));
        if (right.lengthSquared() < 1.0E-6) {
            right = new Vec3d(1.0, 0.0, 0.0);
        }
        right = right.normalize();
        Vec3d up = right.crossProduct(forward).normalize();
        return new Vec3d(
                relative.dotProduct(right),
                relative.dotProduct(up),
                -relative.dotProduct(forward));
    }

    /**
     * Projects camera-space {@code cameraSpace} onto a {@code viewportWidth} by
     * {@code viewportHeight} screen, with the vertical field of view in degrees.
     *
     * @return the point, or null when it is behind the camera or the viewport is
     *         degenerate
     */
    public static ScreenPoint project(Vec3d cameraSpace, double fovDegrees, int viewportWidth, int viewportHeight) {
        if (cameraSpace == null || viewportWidth <= 0 || viewportHeight <= 0
                || fovDegrees <= 0.0 || fovDegrees >= 180.0) {
            return null;
        }
        double depth = -cameraSpace.z;
        if (depth <= NEAR_PLANE) {
            return null;
        }
        double focal = 1.0 / Math.tan(Math.toRadians(fovDegrees) / 2.0);
        double aspect = viewportWidth / (double) viewportHeight;
        double ndcX = cameraSpace.x * focal / aspect / depth;
        double ndcY = cameraSpace.y * focal / depth;
        float x = (float) ((ndcX * 0.5 + 0.5) * viewportWidth);
        float y = (float) ((1.0 - (ndcY * 0.5 + 0.5)) * viewportHeight);
        boolean onScreen = x >= 0.0F && x <= viewportWidth && y >= 0.0F && y <= viewportHeight;
        return new ScreenPoint(x, y, range(cameraSpace), onScreen);
    }

    /** Pulls an off-screen point inside {@code margin}, keeping its range. */
    public static ScreenPoint clamp(ScreenPoint point, int viewportWidth, int viewportHeight, float margin) {
        if (point == null) {
            return null;
        }
        float limitX = Math.max(0.0F, (viewportWidth - 1) - margin);
        float limitY = Math.max(0.0F, (viewportHeight - 1) - margin);
        float x = Math.min(limitX, Math.max(margin, point.x()));
        float y = Math.min(limitY, Math.max(margin, point.y()));
        return new ScreenPoint(x, y, point.blocks(), point.onScreen() && x == point.x() && y == point.y());
    }

    /** Straight-line range in blocks, rounded. */
    public static int range(Vec3d cameraSpace) {
        return (int) Math.round(Math.sqrt(cameraSpace.lengthSquared()));
    }

    /** {@code 24 m} for a range in blocks. */
    public static String rangeText(int blocks) {
        return Math.max(0, blocks) + " m";
    }

    private WaypointMath() {
    }
}
