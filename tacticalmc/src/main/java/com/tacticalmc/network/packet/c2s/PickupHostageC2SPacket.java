package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/** Asks the server to take the active hostage when the player is close enough. */
public record PickupHostageC2SPacket() implements C2SPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "pickup_hostage");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
    }

    public static PickupHostageC2SPacket read(PacketByteBuf buf) {
        return new PickupHostageC2SPacket();
    }
}
