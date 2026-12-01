package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-authored choices for the loadout screen: for each class the CGM item
 * ids allowed in the primary, secondary and gadget slots. Derived from
 * {@code ModConfigs.CgmItems} by the loadout manager, so the client never
 * hardcodes a weapon id.
 */
public record LoadoutOptionsS2CPacket(List<ClassOption> classes) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "loadout_options");
    public static final int MAX_CLASSES = 8;

    public record ClassOption(
            String classId,
            List<String> primaries,
            List<String> secondaries,
            List<String> gadgets) {
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(this.classes.size());
        for (ClassOption option : this.classes) {
            buf.writeString(option.classId(), PacketIo.MAX_ID);
            PacketIo.writeStringList(buf, option.primaries());
            PacketIo.writeStringList(buf, option.secondaries());
            PacketIo.writeStringList(buf, option.gadgets());
        }
    }

    public static LoadoutOptionsS2CPacket read(PacketByteBuf buf) {
        int size = PacketIo.readSize(buf, MAX_CLASSES);
        List<ClassOption> classes = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            classes.add(new ClassOption(
                    buf.readString(PacketIo.MAX_ID),
                    PacketIo.readStringList(buf, 32),
                    PacketIo.readStringList(buf, 32),
                    PacketIo.readStringList(buf, 32)));
        }
        return new LoadoutOptionsS2CPacket(classes);
    }
}
