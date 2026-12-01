package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Blind effect for one player. {@code intensity} is 0..1 and scales with how
 * close the player was to the grenade; the client fades the whiteout over
 * {@code durationTicks} and plays {@code ModRegistries.FLASHBANG}.
 */
public record FlashbangS2CPacket(
        int durationTicks,
        float intensity,
        double x,
        double y,
        double z) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "flashbang");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(this.durationTicks);
        buf.writeFloat(this.intensity);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
    }

    public static FlashbangS2CPacket read(PacketByteBuf buf) {
        return new FlashbangS2CPacket(
                buf.readVarInt(),
                buf.readFloat(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble());
    }
}
