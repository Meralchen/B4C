package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Full TAB scoreboard snapshot. Rows arrive in display order and are grouped
 * by {@code team} client-side (Sword attackers, Rook defenders); {@code carrier}
 * marks the attacker currently escorting the hostage.
 */
public record ScoreboardS2CPacket(List<Row> rows) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "scoreboard");
    public static final int MAX_ROWS = 16;

    public record Row(
            UUID playerId,
            String name,
            String team,
            int kills,
            int deaths,
            int assists,
            int score,
            int ping,
            boolean alive,
            boolean carrier) {
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(this.rows.size());
        for (Row row : this.rows) {
            buf.writeUuid(row.playerId());
            buf.writeString(row.name(), PacketIo.MAX_NAME);
            buf.writeString(row.team(), 16);
            buf.writeVarInt(row.kills());
            buf.writeVarInt(row.deaths());
            buf.writeVarInt(row.assists());
            buf.writeVarInt(row.score());
            buf.writeVarInt(row.ping());
            buf.writeBoolean(row.alive());
            buf.writeBoolean(row.carrier());
        }
    }

    public static ScoreboardS2CPacket read(PacketByteBuf buf) {
        int size = PacketIo.readSize(buf, MAX_ROWS);
        List<Row> rows = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(new Row(
                    buf.readUuid(),
                    buf.readString(PacketIo.MAX_NAME),
                    buf.readString(16),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readBoolean()));
        }
        return new ScoreboardS2CPacket(rows);
    }
}
