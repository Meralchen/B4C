package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Asks the server for the killcam of the given round. The server only answers
 * dead players and only while that round's buffer is still held.
 */
public record KillcamRequestC2SPacket(int round) implements C2SPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "killcam_request");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(this.round);
    }

    public static KillcamRequestC2SPacket read(PacketByteBuf buf) {
        return new KillcamRequestC2SPacket(buf.readVarInt());
    }
}
