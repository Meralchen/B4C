package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import com.tacticalmc.network.PacketIo;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * The loadout screen's confirmation. The server validates every id against the
 * class options before applying it; an empty string leaves a slot unchanged.
 */
public record SelectLoadoutC2SPacket(
        String classId,
        String primaryId,
        String secondaryId,
        String gadgetId) implements C2SPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "select_loadout");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.classId, PacketIo.MAX_ID);
        buf.writeString(this.primaryId, PacketIo.MAX_ID);
        buf.writeString(this.secondaryId, PacketIo.MAX_ID);
        buf.writeString(this.gadgetId, PacketIo.MAX_ID);
    }

    public static SelectLoadoutC2SPacket read(PacketByteBuf buf) {
        return new SelectLoadoutC2SPacket(
                buf.readString(PacketIo.MAX_ID),
                buf.readString(PacketIo.MAX_ID),
                buf.readString(PacketIo.MAX_ID),
                buf.readString(PacketIo.MAX_ID));
    }
}
