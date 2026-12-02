package com.tacticalmc.client.hud;

import com.tacticalmc.network.packet.s2c.IntroS2CPacket;

import java.util.List;

/**
 * Smoothly travels through the arena's captured intro poses. The path is
 * eased in and out, and the look direction is interpolated on the shortest
 * angle so the camera never spins the long way round between two poses.
 */
public final class IntroPlayback {
    private final String mapId;
    private final List<IntroS2CPacket.Pose> poses;
    private final int durationTicks;
    private int ticks;

    public IntroPlayback(IntroS2CPacket packet) {
        this.mapId = packet.mapId();
        this.poses = packet.poses();
        this.durationTicks = Math.max(1, packet.durationTicks());
    }

    public static IntroPlayback of(IntroS2CPacket packet) {
        return packet == null || packet.poses().size() < 2 ? null : new IntroPlayback(packet);
    }

    public void advance() {
        if (this.ticks < this.durationTicks) {
            this.ticks++;
        }
    }

    public boolean active() {
        return this.poses.size() >= 2 && this.ticks < this.durationTicks;
    }

    public String mapId() {
        return this.mapId;
    }

    public View view() {
        if (this.poses.size() < 2) {
            return null;
        }
        float progress = this.durationTicks <= 1 ? 1.0F
                : Math.min(1.0F, this.ticks / (float) this.durationTicks);
        float eased = smoothstep(progress);
        float scaled = eased * (this.poses.size() - 1);
        int first = Math.min(this.poses.size() - 2, (int) Math.floor(scaled));
        float local = scaled - first;
        IntroS2CPacket.Pose from = this.poses.get(first);
        IntroS2CPacket.Pose to = this.poses.get(first + 1);
        double x = lerp(from.x(), to.x(), local);
        double y = lerp(from.y(), to.y(), local);
        double z = lerp(from.z(), to.z(), local);
        float yaw = lerpAngle(from.yaw(), to.yaw(), local);
        float pitch = (float) lerp(from.pitch(), to.pitch(), local);
        return new View(x, y, z, yaw, pitch);
    }

    public static float smoothstep(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    public static float lerpAngle(float from, float to, float amount) {
        float delta = ((to - from) % 360.0F + 540.0F) % 360.0F - 180.0F;
        return from + delta * amount;
    }

    private static double lerp(double from, double to, float amount) {
        return from + (to - from) * amount;
    }

    public record View(double x, double y, double z, float yaw, float pitch) {
    }
}
