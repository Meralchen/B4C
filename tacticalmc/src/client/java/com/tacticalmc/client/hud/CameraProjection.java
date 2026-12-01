package com.tacticalmc.client.hud;

import com.tacticalmc.waypoint.WaypointMath;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import org.joml.Matrix4f;

/**
 * The field of view the current frame is really drawn with, read from the
 * world render's projection matrix. The FOV setting alone is wrong while
 * sprinting, aiming down sights or under the speed effect, which is why the
 * HUD markers drifted; the projection carries every multiplier, and
 * {@link WaypointMath#fovFromProjection} turns its {@code m11} term back into
 * the angle.
 *
 * <p>Captured in {@code WorldRenderEvents.LAST}, which runs before the HUD in
 * the same frame, and falls back to the configured FOV until the first frame
 * has been seen.
 */
@Environment(EnvType.CLIENT)
public final class CameraProjection {
    private static volatile double verticalFov = WaypointMath.DEFAULT_FOV;

    public static void register() {
        WorldRenderEvents.LAST.register(CameraProjection::capture);
    }

    /** The frame's vertical FOV in degrees. */
    public static double verticalFov() {
        return verticalFov;
    }

    private static void capture(WorldRenderContext context) {
        if (context == null) {
            return;
        }
        Matrix4f projection = context.projectionMatrix();
        if (projection == null) {
            return;
        }
        verticalFov = WaypointMath.fovFromProjection(projection.m11());
    }

    private CameraProjection() {
    }
}
