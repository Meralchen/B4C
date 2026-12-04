package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * Authoritative match snapshot: the phase name from the round controller
 * ({@code LOBBY}, {@code MATCHMAKING}, {@code MAP_INTRO}, {@code LOADOUT_SELECT},
 * {@code PRE_ROUND_FREEZE}, {@code ACTIVE_ROUND}, {@code ROUND_END},
 * {@code KILLCAM_REPLAY}, {@code MATCH_PODIUM}), the map, the receiving player's
 * team and the live score. Sent on every phase and score change.
 *
 * <p>{@code roundWinnerTeam} and {@code roundReason} are the just-finished
 * round's result, which is what the ROUND_END card draws; both are null/empty
 * outside a finished round.
 */
public record MatchStateS2CPacket(
        String matchId,
        String phase,
        String mapId,
        String team,
        int round,
        int attackerScore,
        int defenderScore,
        int timerSeconds,
        int aliveAttackers,
        int aliveDefenders,
        String winnerTeam,
        String roundWinnerTeam,
        String roundReason) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "match_state");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeString(this.matchId, PacketIo.MAX_STRING);
        buf.writeString(this.phase, 32);
        buf.writeString(this.mapId, PacketIo.MAX_ID);
        buf.writeString(this.team, 16);
        buf.writeVarInt(this.round);
        buf.writeVarInt(this.attackerScore);
        buf.writeVarInt(this.defenderScore);
        buf.writeVarInt(this.timerSeconds);
        buf.writeVarInt(this.aliveAttackers);
        buf.writeVarInt(this.aliveDefenders);
        PacketIo.writeNullableString(buf, this.winnerTeam);
        PacketIo.writeNullableString(buf, this.roundWinnerTeam);
        PacketIo.writeNullableString(buf, this.roundReason == null || this.roundReason.isEmpty()
                ? null
                : this.roundReason);
    }

    public static MatchStateS2CPacket read(PacketByteBuf buf) {
        return new MatchStateS2CPacket(
                buf.readString(PacketIo.MAX_STRING),
                buf.readString(32),
                buf.readString(PacketIo.MAX_ID),
                buf.readString(16),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                PacketIo.readNullableString(buf),
                PacketIo.readNullableString(buf),
                PacketIo.readNullableString(buf));
    }
}
