package com.fpscraft.net;

import com.fpscraft.FpsCraft;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.List;

/** Channel names and the server-side send helpers. */
public final class FpsNet {
    public static final Identifier HUD = id("hud");
    public static final Identifier HIT = id("hit");
    public static final Identifier KILLCAM = id("killcam");
    public static final Identifier NOTIFY = id("notify");
    public static final Identifier DRONE = id("drone");
    public static final Identifier RELOAD = id("reload");
    public static final Identifier CLASS = id("class");
    public static final Identifier DRONE_REQUEST = id("drone_request");
    public static final Identifier PING = id("ping");

    private static Identifier id(String path) {
        return new Identifier("fpscraft", path);
    }

    public static void sendHud(ServerPlayerEntity player, HudPayload payload) {
        PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            payload.write(buf);
            ServerPlayNetworking.send(player, HUD, buf);
        } catch (Exception e) {
            FpsCraft.LOGGER.error("Failed to send HUD payload", e);
        }
    }

    public static void sendHit(ServerPlayerEntity player, boolean headshot) {
        PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeBoolean(headshot);
        buf.writeVarInt(headshot ? 10 : 8);
        ServerPlayNetworking.send(player, HIT, buf);
    }

    public static void sendKillcam(ServerPlayerEntity player, int entityId, String killer, int ticks) {
        PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeVarInt(entityId);
        buf.writeString(killer, 32);
        buf.writeVarInt(ticks);
        ServerPlayNetworking.send(player, KILLCAM, buf);
    }

    public static void sendNotify(ServerPlayerEntity player, String text, int color, int ticks) {
        PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeString(text, 128);
        buf.writeInt(color);
        buf.writeVarInt(ticks);
        ServerPlayNetworking.send(player, NOTIFY, buf);
    }

    public static void sendDrone(ServerPlayerEntity player, int entityId, int ticks, boolean active) {
        PacketByteBuf buf = new PacketByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeVarInt(entityId);
        buf.writeVarInt(ticks);
        buf.writeBoolean(active);
        ServerPlayNetworking.send(player, DRONE, buf);
    }

    public static void sendAll(Iterable<ServerPlayerEntity> players, java.util.function.Consumer<ServerPlayerEntity> action) {
        for (ServerPlayerEntity p : players) {
            action.accept(p);
        }
    }

    public static void broadcastNotify(Iterable<ServerPlayerEntity> players, String text, int color, int ticks) {
        for (ServerPlayerEntity p : players) {
            sendNotify(p, text, color, ticks);
        }
    }

    public static List<Identifier> all() {
        return List.of(HUD, HIT, KILLCAM, NOTIFY, DRONE, RELOAD, CLASS, DRONE_REQUEST, PING);
    }

    private FpsNet() {
    }
}
