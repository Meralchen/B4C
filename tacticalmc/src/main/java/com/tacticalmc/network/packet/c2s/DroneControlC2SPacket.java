package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * One tick of drone input from the pilot. Axes are -1..1, {@code yaw}/{@code pitch}
 * are absolute degrees, and {@code exit} releases the drone back to hover mode.
 * Throttled client-side; the server clamps the values again before applying.
 */
public record DroneControlC2SPacket(
        float forward,
        float strafe,
        float vertical,
        float yaw,
        float pitch,
        boolean firing,
        boolean exit) implements C2SPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "drone_control");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeFloat(this.forward);
        buf.writeFloat(this.strafe);
        buf.writeFloat(this.vertical);
        buf.writeFloat(this.yaw);
        buf.writeFloat(this.pitch);
        buf.writeBoolean(this.firing);
        buf.writeBoolean(this.exit);
    }

    public static DroneControlC2SPacket read(PacketByteBuf buf) {
        return new DroneControlC2SPacket(
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readBoolean());
    }
}
