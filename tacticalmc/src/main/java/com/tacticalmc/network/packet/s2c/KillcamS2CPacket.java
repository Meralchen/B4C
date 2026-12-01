package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * The killer's last six seconds, one frame per tick (120 frames at 20 TPS,
 * capped at {@link #MAX_FRAMES} for a lagging server). Frame {@code tick} is
 * relative to the start of the buffer; the client plays them back at 20 TPS in
 * Task 21.
 */
public record KillcamS2CPacket(
        String killerName,
        String victimName,
        String weaponId,
        int round,
        List<Frame> frames) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "killcam");
    public static final int MAX_FRAMES = 200;

    public record Frame(
            int tick,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            float health,
            String itemId,
            boolean aiming,
            boolean firing) {
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.killerName, PacketIo.MAX_NAME);
        buf.writeString(this.victimName, PacketIo.MAX_NAME);
        buf.writeString(this.weaponId, PacketIo.MAX_ID);
        buf.writeVarInt(this.round);
        buf.writeVarInt(this.frames.size());
        for (Frame frame : this.frames) {
            buf.writeVarInt(frame.tick());
            buf.writeDouble(frame.x());
            buf.writeDouble(frame.y());
            buf.writeDouble(frame.z());
            buf.writeFloat(frame.yaw());
            buf.writeFloat(frame.pitch());
            buf.writeFloat(frame.health());
            buf.writeString(frame.itemId(), PacketIo.MAX_ID);
            buf.writeBoolean(frame.aiming());
            buf.writeBoolean(frame.firing());
        }
    }

    public static KillcamS2CPacket read(PacketByteBuf buf) {
        String killerName = buf.readString(PacketIo.MAX_NAME);
        String victimName = buf.readString(PacketIo.MAX_NAME);
        String weaponId = buf.readString(PacketIo.MAX_ID);
        int round = buf.readVarInt();
        int size = PacketIo.readSize(buf, MAX_FRAMES);
        List<Frame> frames = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            frames.add(new Frame(
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readString(PacketIo.MAX_ID),
                    buf.readBoolean(),
                    buf.readBoolean()));
        }
        return new KillcamS2CPacket(killerName, victimName, weaponId, round, frames);
    }
}
