package com.tacticalmc.network.packet.s2c;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.network.S2CPacket;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;

/**
 * FPV drone camera control. {@code ENTER} switches the client camera to the
 * drone, {@code STATE} updates its position and remaining battery, {@code EXIT}
 * returns the camera to the player. Sent only to the drone's owner.
 */
public record DroneCameraS2CPacket(
        Action action,
        int droneEntityId,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        int batteryTicks,
        float health) implements S2CPacket {

    public static final Identifier ID = new Identifier(TacticalMod.MOD_ID, "drone_camera");

    public enum Action {
        ENTER,
        STATE,
        EXIT
    }

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public void write(PacketByteBuf buf) {
        buf.writeEnumConstant(this.action);
        buf.writeVarInt(this.droneEntityId);
        buf.writeDouble(this.x);
        buf.writeDouble(this.y);
        buf.writeDouble(this.z);
        buf.writeFloat(this.yaw);
        buf.writeFloat(this.pitch);
        buf.writeVarInt(this.batteryTicks);
        buf.writeFloat(this.health);
    }

    public static DroneCameraS2CPacket read(PacketByteBuf buf) {
        return new DroneCameraS2CPacket(
                buf.readEnumConstant(Action.class),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readFloat());
    }
}
