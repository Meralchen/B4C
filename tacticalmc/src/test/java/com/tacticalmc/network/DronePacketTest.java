package com.tacticalmc.network;

import com.tacticalmc.network.packet.c2s.DroneControlC2SPacket;
import com.tacticalmc.network.packet.s2c.DroneCameraS2CPacket;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The drone camera and control channels survive a full buffer round trip. */
class DronePacketTest {
    @Test
    void cameraPacketCarriesEnterAndExit() {
        PacketByteBuf buf = PacketByteBufs.create();
        try {
            DroneCameraS2CPacket sent = new DroneCameraS2CPacket(
                    DroneCameraS2CPacket.Action.ENTER, 42,
                    12.5D, 64.0D, -7.25D, 90.0F, -12.0F, 160, 6.0F);
            sent.write(buf);
            DroneCameraS2CPacket read = DroneCameraS2CPacket.read(buf);

            assertEquals(DroneCameraS2CPacket.Action.ENTER, read.action());
            assertEquals(42, read.droneEntityId());
            assertEquals(12.5D, read.x());
            assertEquals(160, read.batteryTicks());

            PacketByteBuf exitBuf = PacketByteBufs.create();
            try {
                new DroneCameraS2CPacket(DroneCameraS2CPacket.Action.EXIT, -1,
                        0.0D, 0.0D, 0.0D, 0.0F, 0.0F, 0, 0.0F).write(exitBuf);
                DroneCameraS2CPacket exit = DroneCameraS2CPacket.read(exitBuf);
                assertEquals(DroneCameraS2CPacket.Action.EXIT, exit.action());
                assertEquals(-1, exit.droneEntityId());
            } finally {
                exitBuf.release();
            }
        } finally {
            buf.release();
        }
    }

    @Test
    void exitControlRoundTrips() {
        PacketByteBuf buf = PacketByteBufs.create();
        try {
            DroneControlC2SPacket sent = new DroneControlC2SPacket(
                    0.0F, 0.0F, 0.0F, 45.0F, -10.0F, false, true);
            sent.write(buf);
            DroneControlC2SPacket read = DroneControlC2SPacket.read(buf);

            assertTrue(read.exit());
            assertEquals(45.0F, read.yaw());
            assertEquals(-10.0F, read.pitch());
        } finally {
            buf.release();
        }
    }
}
