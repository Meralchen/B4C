package com.tacticalmc.network;

import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PodiumPacketTest {
    @Test
    void theRowSurvivesTheNetworkRoundTrip() {
        PodiumS2CPacket sent = new PodiumS2CPacket(11.0D, 66.0D, 21.5D, 2.5D);
        PacketByteBuf buffer = PacketByteBufs.create();
        sent.write(buffer);
        assertEquals(sent, PodiumS2CPacket.read(buffer));
    }
}
