package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * One killfeed row. {@code weaponId} is the CGM item id (or {@code tacticalmc:hostage}
 * for the hostage execution), {@code streak} is the killer's current killstreak
 * so the HUD can raise a banner without a second packet.
 */
public record KillfeedS2CPacket(
        String killerName,
        String victimName,
        String weaponId,
        String killerTeam,
        String victimTeam,
        boolean headshot,
        boolean hostageKill,
        int streak) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "killfeed");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.killerName, PacketIo.MAX_NAME);
        buf.writeString(this.victimName, PacketIo.MAX_NAME);
        buf.writeString(this.weaponId, PacketIo.MAX_ID);
        buf.writeString(this.killerTeam, 16);
        buf.writeString(this.victimTeam, 16);
        buf.writeBoolean(this.headshot);
        buf.writeBoolean(this.hostageKill);
        buf.writeVarInt(this.streak);
    }

    public static KillfeedS2CPacket read(PacketByteBuf buf) {
        return new KillfeedS2CPacket(
                buf.readString(PacketIo.MAX_NAME),
                buf.readString(PacketIo.MAX_NAME),
                buf.readString(PacketIo.MAX_ID),
                buf.readString(16),
                buf.readString(16),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt());
    }
}
