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
 * Live loadout roster for the loadout screen and the scoreboard cards: one
 * entry per player with their team, picked class, selected CGM items and ready
 * flag. An empty id means the slot is still unchosen.
 */
public record LoadoutStateS2CPacket(boolean selectionOpen, List<Entry> entries) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "loadout_state");
    public static final int MAX_ENTRIES = 16;

    public record Entry(
            UUID playerId,
            String playerName,
            String team,
            String classId,
            String primaryId,
            String secondaryId,
            String gadgetId,
            boolean ready) {
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeBoolean(this.selectionOpen);
        buf.writeVarInt(this.entries.size());
        for (Entry entry : this.entries) {
            buf.writeUuid(entry.playerId());
            buf.writeString(entry.playerName(), PacketIo.MAX_NAME);
            buf.writeString(entry.team(), 16);
            buf.writeString(entry.classId(), PacketIo.MAX_ID);
            buf.writeString(entry.primaryId(), PacketIo.MAX_ID);
            buf.writeString(entry.secondaryId(), PacketIo.MAX_ID);
            buf.writeString(entry.gadgetId(), PacketIo.MAX_ID);
            buf.writeBoolean(entry.ready());
        }
    }

    public static LoadoutStateS2CPacket read(PacketByteBuf buf) {
        boolean open = buf.readBoolean();
        int size = PacketIo.readSize(buf, MAX_ENTRIES);
        List<Entry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(
                    buf.readUuid(),
                    buf.readString(PacketIo.MAX_NAME),
                    buf.readString(16),
                    buf.readString(PacketIo.MAX_ID),
                    buf.readString(PacketIo.MAX_ID),
                    buf.readString(PacketIo.MAX_ID),
                    buf.readString(PacketIo.MAX_ID),
                    buf.readBoolean()));
        }
        return new LoadoutStateS2CPacket(open, entries);
    }
}
