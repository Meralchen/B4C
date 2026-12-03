package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * The hostage's state as the HUD needs it: waiting, carried (with the carrier
 * and the distance left to extraction), rescued, or idle between rounds. Sent
 * on every change and every second while carried, so the objective line and the
 * extraction distance stay live instead of the HUD guessing from the phase.
 */
public record ObjectiveStateS2CPacket(
        String state,
        String carrier,
        int distance,
        boolean found) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "objective_state");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.state, 16);
        PacketIo.writeNullableString(buf, this.carrier);
        buf.writeVarInt(this.distance);
        buf.writeBoolean(this.found);
    }

    public static ObjectiveStateS2CPacket read(PacketByteBuf buf) {
        return new ObjectiveStateS2CPacket(
                buf.readString(16),
                PacketIo.readNullableString(buf),
                buf.readVarInt(),
                buf.readBoolean());
    }
}
