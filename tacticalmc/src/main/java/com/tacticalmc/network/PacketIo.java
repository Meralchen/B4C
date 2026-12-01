package com.tacticalmc.network;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.PacketByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Bounded serialization helpers. Every string and list length is capped so a
 * malicious or buggy peer cannot allocate unbounded memory from a payload.
 */
public final class PacketIo {
    public static final int MAX_STRING = 128;
    public static final int MAX_NAME = 64;
    public static final int MAX_ID = 64;

    private PacketIo() {
    }

    public static void writeNullableString(PacketByteBuf buf, String value) {
        if (value == null) {
            buf.writeBoolean(false);
            return;
        }
        buf.writeBoolean(true);
        buf.writeString(value, MAX_STRING);
    }

    public static String readNullableString(PacketByteBuf buf) {
        return buf.readBoolean() ? buf.readString(MAX_STRING) : null;
    }

    public static int readSize(PacketByteBuf buf, int cap) {
        int size = buf.readVarInt();
        if (size < 0 || size > cap) {
            throw new DecoderException("Invalid list size " + size + " (cap " + cap + ")");
        }
        return size;
    }

    public static void writeStringList(PacketByteBuf buf, List<String> values) {
        buf.writeVarInt(values.size());
        for (String value : values) {
            buf.writeString(value, MAX_ID);
        }
    }

    public static List<String> readStringList(PacketByteBuf buf, int cap) {
        int size = readSize(buf, cap);
        List<String> values = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            values.add(buf.readString(MAX_ID));
        }
        return values;
    }
}
