package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.entity.HostageEntity;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import com.mojang.blaze3d.systems.RenderSystem;

/**
 * The hostage's box outline, drawn after the entities with the depth test off
 * so it reads through the cabin walls. It only ever outlines the
 * {@link HostageEntity} named by a {@code HOSTAGE} waypoint, never a player, so
 * a carried hostage cannot be traced through walls on the carrier.
 *
 * <p>Off while a screen is open or the HUD is hidden, like the markers.
 */
@Environment(EnvType.CLIENT)
public final class HostageOutline {
    /** Room around the box so the lines are not hidden by the model. */
    private static final double EXPAND = 0.08D;

    public static void register() {
        WorldRenderEvents.LAST.register(HostageOutline::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null || context == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        if (!"LIVE".equals(ClientGameState.phase())) {
            return;
        }
        WaypointS2CPacket packet = ClientGameState.waypoints();
        if (packet == null || !(context.consumers() instanceof VertexConsumerProvider.Immediate immediate)) {
            return;
        }
        CameraPosition camera = CameraPosition.of(context);
        MatrixStack matrices = context.matrixStack();
        matrices.push();
        matrices.translate(-camera.x(), -camera.y(), -camera.z());
        VertexConsumer lines = immediate.getBuffer(RenderLayer.getLines());
        boolean drew = false;
        for (WaypointS2CPacket.Waypoint waypoint : packet.waypoints()) {
            if (waypoint.type() != WaypointS2CPacket.Type.HOSTAGE || waypoint.entityId() < 0) {
                continue;
            }
            Entity entity = client.world.getEntityById(waypoint.entityId());
            if (!(entity instanceof HostageEntity)) {
                continue;
            }
            WorldRenderer.drawBox(matrices, lines, entity.getBoundingBox().expand(EXPAND),
                    0.34F, 0.85F, 0.54F, 0.95F);
            drew = true;
        }
        matrices.pop();
        if (!drew) {
            return;
        }
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        immediate.draw(RenderLayer.getLines());
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    /** The camera's world position, read once per frame. */
    private record CameraPosition(double x, double y, double z) {
        static CameraPosition of(WorldRenderContext context) {
            Vec3d pos = context.camera().getPos();
            return new CameraPosition(pos.x, pos.y, pos.z);
        }
    }

    private HostageOutline() {
    }
}
