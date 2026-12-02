package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * The pre-round camera path captured with {@code /b4c arena intro pos}.
 * The server sends it when the match enters {@code MAP_INTRO}, and the client
 * glides through the poses while the map card is on screen.
 */
public record IntroS2CPacket(String mapId, int durationTicks, List<Pose> poses) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "intro");
    public static final int MAX_POSES = 32;

    public record Pose(double x, double y, double z, float yaw, float pitch) {
    }

    public IntroS2CPacket {
        poses = poses == null ? List.of() : List.copyOf(poses);
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.mapId, PacketIo.MAX_ID);
        buf.writeVarInt(this.durationTicks);
        buf.writeVarInt(this.poses.size());
        for (Pose pose : this.poses) {
            buf.writeDouble(pose.x());
            buf.writeDouble(pose.y());
            buf.writeDouble(pose.z());
            buf.writeFloat(pose.yaw());
            buf.writeFloat(pose.pitch());
        }
    }

    public static IntroS2CPacket read(PacketByteBuf buf) {
        String mapId = buf.readString(PacketIo.MAX_ID);
        int duration = buf.readVarInt();
        int size = PacketIo.readSize(buf, MAX_POSES);
        List<Pose> poses = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            poses.add(new Pose(buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat(), buf.readFloat()));
        }
        return new IntroS2CPacket(mapId, duration, poses);
    }
}
