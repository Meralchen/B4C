package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/** Toggles the sender's ready flag during {@code LOADOUT_SELECT}. */
public record ReadyC2SPacket(boolean ready) implements C2SPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "ready");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeBoolean(this.ready);
    }

    public static ReadyC2SPacket read(PacketByteBuf buf) {
        return new ReadyC2SPacket(buf.readBoolean());
    }
}
