package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Tells the server that this client has a player entity in the match world.
 * A spawn teleport sent before that point is dropped on the client, so the
 * server waits for this packet instead of guessing when the client is ready.
 */
public record SpawnReadyC2SPacket() implements C2SPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "spawn_ready");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
    }

    public static SpawnReadyC2SPacket read(PacketByteBuf buf) {
        return new SpawnReadyC2SPacket();
    }
}
