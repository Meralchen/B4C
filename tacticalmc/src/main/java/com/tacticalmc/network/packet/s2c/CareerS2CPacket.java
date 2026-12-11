package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.match.CareerLog;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** The sender's last rounds, newest first, for the lobby's CAREER panel. */
public record CareerS2CPacket(List<CareerLog.Entry> entries) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "career");

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(this.entries.size());
        for (CareerLog.Entry entry : this.entries) {
            buf.writeString(entry.date());
            buf.writeString(entry.map());
            buf.writeString(entry.result());
            buf.writeVarInt(entry.kills());
            buf.writeVarInt(entry.deaths());
        }
    }

    public static CareerS2CPacket read(PacketByteBuf buf) {
        int size = buf.readVarInt();
        List<CareerLog.Entry> entries = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            entries.add(new CareerLog.Entry(buf.readString(), buf.readString(),
                    buf.readString(), buf.readVarInt(), buf.readVarInt()));
        }
        return new CareerS2CPacket(entries);
    }
}
