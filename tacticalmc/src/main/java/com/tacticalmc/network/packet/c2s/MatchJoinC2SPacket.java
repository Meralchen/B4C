package com.tacticalmc.network.packet.c2s;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.C2SPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Sent once, after a client that came from the matchmaking countdown has joined
 * the game server: it carries the ticket the coordinator dealt, so the server
 * knows which match and map to start instead of leaving the player standing in
 * the lobby.
 */
public record MatchJoinC2SPacket(String matchId, String mapId, String team, String token)
        implements C2SPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "match_join");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.matchId == null ? "" : this.matchId, 64);
        buf.writeString(this.mapId == null ? "" : this.mapId, 64);
        buf.writeString(this.team == null ? "" : this.team, 16);
        // A signed ticket is longer than the vanilla 64-character default: the
        // claims plus an HMAC signature. The server reads the same bound.
        buf.writeString(this.token == null ? "" : this.token, 512);
    }

    public static MatchJoinC2SPacket read(PacketByteBuf buf) {
        return new MatchJoinC2SPacket(
                buf.readString(64), buf.readString(64), buf.readString(16), buf.readString(512));
    }
}
