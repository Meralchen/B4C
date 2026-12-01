package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.waypoint.WaypointMath;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * The world markers, drawn on the HUD after the world so they show through
 * walls: a 10x8 pin head on an 11 px stem with its label and range above it.
 * Positions come from {@code WaypointS2CPacket}; a marker with an entity id
 * follows that entity with the frame's interpolation instead of the static
 * coordinates, so the hostage pin does not lag a tick behind.
 *
 * <p>Projection is {@link WaypointMath} (checked on a server) with the FOV the
 * frame was drawn with ({@link CameraProjection}), and an off-screen marker is
 * pulled to the edge of the view so the objective always has a direction.
 * Nothing is drawn while a screen is open, the HUD is hidden, or the match is
 * no longer live.
 */
@Environment(EnvType.CLIENT)
public final class WaypointOverlay {
    /** Distance from the frame edge for a clamped marker, in GUI pixels. */
    private static final float EDGE_MARGIN = 24.0F;
    /** How far above the entity's feet its marker floats. */
    private static final double HOSTAGE_LIFT = 1.6D;
    private static final double EXTRACTION_LIFT = 1.0D;

    private record Marker(WaypointS2CPacket.Waypoint waypoint, WaypointMath.ScreenPoint point) {
    }

    public static void register() {
        HudRenderCallback.EVENT.register(WaypointOverlay::render);
    }

    private static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        if (!"LIVE".equals(ClientGameState.phase())) {
            return;
        }
        WaypointS2CPacket packet = ClientGameState.waypoints();
        if (packet == null || packet.waypoints().isEmpty()) {
            return;
        }
        Camera camera = client.gameRenderer.getCamera();
        Vec3d eye = camera.getPos();
        double fov = CameraProjection.verticalFov();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();

        List<Marker> markers = new ArrayList<>();
        for (WaypointS2CPacket.Waypoint waypoint : packet.waypoints()) {
            Vec3d at = position(client, waypoint, tickDelta);
            if (at == null) {
                continue;
            }
            Vec3d cameraSpace = WaypointMath.toCameraSpace(at.subtract(eye), camera.getYaw(), camera.getPitch());
            WaypointMath.ScreenPoint point = WaypointMath.project(cameraSpace, fov, width, height);
            if (point == null) {
                continue;
            }
            markers.add(new Marker(waypoint, WaypointMath.clamp(point, width, height, EDGE_MARGIN)));
        }
        if (markers.isEmpty()) {
            return;
        }
        try (TacticalUiKit kit = TacticalUiKit.begin(context, width, height)) {
            for (Marker marker : markers) {
                drawMarker(kit, marker);
            }
        }
    }

    /** Where to draw the marker: the tracked entity, else the packet's position. */
    private static Vec3d position(MinecraftClient client, WaypointS2CPacket.Waypoint waypoint, float tickDelta) {
        double lift = waypoint.type() == WaypointS2CPacket.Type.EXTRACTION ? EXTRACTION_LIFT : HOSTAGE_LIFT;
        if (waypoint.entityId() >= 0) {
            Entity entity = client.world.getEntityById(waypoint.entityId());
            if (entity != null && !entity.isRemoved()) {
                return entity.getLerpedPos(tickDelta).add(0.0, lift, 0.0);
            }
        }
        return new Vec3d(waypoint.x(), waypoint.y() + lift, waypoint.z());
    }

    private static void drawMarker(TacticalUiKit kit, Marker marker) {
        TacticalUiKit.Canvas canvas = kit.canvas();
        WaypointMath.ScreenPoint point = marker.point();
        float x = (point.x() - canvas.offsetX()) / canvas.scale();
        float y = (point.y() - canvas.offsetY()) / canvas.scale();
        int color = color(marker.waypoint().type());

        kit.rule(x - 1.0F, y, 2.0F, 11.0F, color);
        kit.rule(x - 5.0F, y - 8.0F, 10.0F, 8.0F, color);
        kit.rule(x - 3.0F, y - 6.0F, 6.0F, 4.0F, 0xFF0B0E12);

        String label = marker.waypoint().label() + "  " + WaypointMath.rangeText(point.blocks());
        int labelWidth = kit.textWidth(label, TacticalUiKit.FONT_BODY);
        float labelY = y - 26.0F;
        kit.rule(x - labelWidth / 2.0F - 4.0F, labelY - 3.0F, labelWidth + 8.0F, 12.0F, 0xB0000000);
        kit.textCentered(label, x, labelY, TacticalUiKit.FONT_BODY, color);
    }

    private static int color(WaypointS2CPacket.Type type) {
        return switch (type) {
            case HOSTAGE -> TacticalUiKit.SUCCESS;
            case EXTRACTION -> TacticalUiKit.ACCENT;
            case OBJECTIVE -> TacticalUiKit.WARNING;
        };
    }

    private WaypointOverlay() {
    }
}
