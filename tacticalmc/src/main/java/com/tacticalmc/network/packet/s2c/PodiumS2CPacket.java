package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * The six-seat row the celebration must frame: its centre and half-width.
 *
 * <p>The client cannot derive this from the local player: a winner is one seat
 * in the row, a loser is a spectator at its centre, and the row itself is the
 * only stable camera target. The server sends the authored row here so the
 * orbit centre and the occlusion test cover every seat, not just the local
 * player's position.
 */
public record PodiumS2CPacket(double centerX, double centerY, double centerZ,
                              double halfWidth) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "podium");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeDouble(this.centerX);
        buf.writeDouble(this.centerY);
        buf.writeDouble(this.centerZ);
        buf.writeDouble(this.halfWidth);
    }

    public static PodiumS2CPacket read(PacketByteBuf buf) {
        return new PodiumS2CPacket(buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble());
    }
}
