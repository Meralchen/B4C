package com.tacticalmc.network;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Client half of the network layer. Sending a C2S packet and registering an S2C
 * receiver both validate the channel against {@link PacketHandler} so a typo
 * fails at startup instead of silently dropping packets. The receivers are
 * attached by the client entrypoint in Task 16.
 */
@Environment(EnvType.CLIENT)
public final class ClientPacketHandler {
    private ClientPacketHandler() {
    }

    public static void send(C2SPacket packet) {
        PacketByteBuf buf = PacketByteBufs.create();
        try {
            packet.write(buf);
        } catch (RuntimeException e) {
            buf.release();
            throw e;
        }
        ClientPlayNetworking.send(packet.id(), buf);
    }

    public static void registerReceiver(Identifier channel, ClientPlayNetworking.PlayChannelHandler handler) {
        if (!PacketHandler.S2C_CHANNELS.contains(channel)) {
            throw new IllegalArgumentException("Not a B4C TaxtixleMC S2C channel: " + channel);
        }
        ClientPlayNetworking.registerGlobalReceiver(channel, handler);
    }
}
