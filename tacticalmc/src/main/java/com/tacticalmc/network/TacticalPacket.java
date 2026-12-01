package com.tacticalmc.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/** Common contract for every Tactical MC packet. */
public interface TacticalPacket {
    Identifier id();

    void write(PacketByteBuf buf);
}
