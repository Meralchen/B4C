package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.PacketIo;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * World markers for the HUD projector. {@code entityId} follows a moving target
 * (the hostage) and is {@code -1} for static markers such as the extraction zone;
 * {@code label} is the already-human-readable tag shown under the marker.
 */
public record WaypointS2CPacket(List<Waypoint> waypoints) implements S2CPacket {
    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "waypoints");
    public static final int MAX_WAYPOINTS = 32;

    public enum Type {
        HOSTAGE,
        EXTRACTION,
        OBJECTIVE
    }

    public record Waypoint(
            Type type,
            String label,
            double x,
            double y,
            double z,
            int entityId) {
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeVarInt(this.waypoints.size());
        for (Waypoint waypoint : this.waypoints) {
            buf.writeEnumConstant(waypoint.type());
            buf.writeString(waypoint.label(), PacketIo.MAX_NAME);
            buf.writeDouble(waypoint.x());
            buf.writeDouble(waypoint.y());
            buf.writeDouble(waypoint.z());
            buf.writeVarInt(waypoint.entityId());
        }
    }

    public static WaypointS2CPacket read(PacketByteBuf buf) {
        int size = PacketIo.readSize(buf, MAX_WAYPOINTS);
        List<Waypoint> waypoints = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            waypoints.add(new Waypoint(
                    buf.readEnumConstant(Type.class),
                    buf.readString(PacketIo.MAX_NAME),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt()));
        }
        return new WaypointS2CPacket(waypoints);
    }
}
