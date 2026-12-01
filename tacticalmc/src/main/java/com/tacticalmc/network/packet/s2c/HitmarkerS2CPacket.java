package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Confirmation for the shooter only. {@code killed} switches the HUD hitmarker
 * to the red kill variant, {@code headshot} adds the headshot tick and sound.
 */
public record HitmarkerS2CPacket(
        boolean headshot,
        boolean killed,
        float damage,
        double distance) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "hitmarker");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeBoolean(this.headshot);
        buf.writeBoolean(this.killed);
        buf.writeFloat(this.damage);
        buf.writeDouble(this.distance);
    }

    public static HitmarkerS2CPacket read(PacketByteBuf buf) {
        return new HitmarkerS2CPacket(
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readDouble());
    }
}
