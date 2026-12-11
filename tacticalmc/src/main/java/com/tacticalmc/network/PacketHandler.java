package com.tacticalmc.network;

import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.c2s.KillcamRequestC2SPacket;
import com.tacticalmc.network.packet.c2s.MatchJoinC2SPacket;
import com.tacticalmc.network.packet.c2s.PickupHostageC2SPacket;
import com.tacticalmc.network.packet.c2s.ReadyC2SPacket;
import com.tacticalmc.network.packet.c2s.SelectLoadoutC2SPacket;
import com.tacticalmc.network.packet.c2s.SpawnReadyC2SPacket;
import com.tacticalmc.network.packet.s2c.CareerS2CPacket;
import com.tacticalmc.network.packet.s2c.CloseLoadoutS2CPacket;
import com.tacticalmc.network.packet.s2c.DroneCameraS2CPacket;
import com.tacticalmc.network.packet.s2c.FlashbangS2CPacket;
import com.tacticalmc.network.packet.s2c.HitmarkerS2CPacket;
import com.tacticalmc.network.packet.s2c.IntroS2CPacket;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.KillfeedS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutOptionsS2CPacket;
import com.tacticalmc.network.packet.s2c.LoadoutStateS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ObjectiveStateS2CPacket;
import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.network.packet.s2c.WaypointS2CPacket;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Channel registry and server-side send helpers. Packets are plain
 * {@link PacketByteBuf} payloads on Fabric channels; the receivers themselves
 * are registered from the entrypoint (Task 16) through
 * {@link #registerServerReceiver(Identifier, ServerPlayNetworking.PlayChannelHandler)}
 * so no gameplay class is referenced here.
 */
public final class PacketHandler {
    /** S2C channels in send order; also used by the client receiver guard. */
    public static final List<Identifier> S2C_CHANNELS = List.of(
            MatchStateS2CPacket.ID,
            ObjectiveStateS2CPacket.ID,
            LoadoutOptionsS2CPacket.ID,
            LoadoutStateS2CPacket.ID,
            KillfeedS2CPacket.ID,
            ScoreboardS2CPacket.ID,
            WaypointS2CPacket.ID,
            FlashbangS2CPacket.ID,
            HitmarkerS2CPacket.ID,
            KillcamS2CPacket.ID,
            DroneCameraS2CPacket.ID,
            IntroS2CPacket.ID,
            PodiumS2CPacket.ID,
            CloseLoadoutS2CPacket.ID,
            CareerS2CPacket.ID);

    /** C2S channels the server will accept a receiver for. */
    public static final List<Identifier> C2S_CHANNELS = List.of(
            SelectLoadoutC2SPacket.ID,
            ReadyC2SPacket.ID,
            KillcamRequestC2SPacket.ID,
            DroneControlC2SPacket.ID,
            MatchJoinC2SPacket.ID,
            PickupHostageC2SPacket.ID,
            SpawnReadyC2SPacket.ID);

    private PacketHandler() {
    }

    public static void send(ServerPlayerEntity player, S2CPacket packet) {
        ServerPlayNetworking.send(player, packet.id(), write(packet));
    }

    public static void sendToAll(MinecraftServer server, S2CPacket packet) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            send(player, packet);
        }
    }

    public static void sendToWorld(ServerWorld world, S2CPacket packet) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            send(player, packet);
        }
    }

    public static void sendToTracking(Entity tracked, S2CPacket packet) {
        for (ServerPlayerEntity player : PlayerLookup.tracking(tracked)) {
            send(player, packet);
        }
    }

    /**
     * Sends to every player within {@code radius} of {@code center}, skipping
     * {@code exclude} when it is not null (typically the acting player).
     */
    public static void sendAround(
            ServerWorld world,
            Vec3d center,
            double radius,
            S2CPacket packet,
            @Nullable ServerPlayerEntity exclude) {
        for (ServerPlayerEntity player : PlayerLookup.around(world, center, radius)) {
            if (player != exclude) {
                send(player, packet);
            }
        }
    }

    /**
     * Registers a C2S receiver, refusing channels this mod does not own. Called
     * from the main entrypoint once the match and loadout managers exist.
     */
    public static void registerServerReceiver(
            Identifier channel,
            ServerPlayNetworking.PlayChannelHandler handler) {
        if (!C2S_CHANNELS.contains(channel)) {
            throw new IllegalArgumentException("Not a B4C TaxtixleMC C2S channel: " + channel);
        }
        ServerPlayNetworking.registerGlobalReceiver(channel, handler);
    }

    private static PacketByteBuf write(TacticalPacket packet) {
        PacketByteBuf buf = PacketByteBufs.create();
        try {
            packet.write(buf);
        } catch (RuntimeException e) {
            buf.release();
            throw e;
        }
        return buf;
    }
}
