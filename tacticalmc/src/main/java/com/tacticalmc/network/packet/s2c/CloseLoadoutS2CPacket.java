package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Sent when LOADOUT ends. The client also closes the screen from the match
 * state, but a client that missed the LIVE state (a slow frame, a screen opened
 * from a stale snapshot) would otherwise keep the loadout over a running round;
 * this packet closes it regardless of the state the client holds.
 */
public record CloseLoadoutS2CPacket() implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "close_loadout");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        // No payload: the packet itself is the instruction.
    }

    public static CloseLoadoutS2CPacket read(PacketByteBuf buf) {
        return new CloseLoadoutS2CPacket();
    }
}
