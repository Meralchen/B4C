package com.tacticalmc.hud;

import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * One killcam at playback: the killer's recorded frames, played at 20 ticks a
 * second for six seconds, with the pose interpolated between frames so the
 * camera does not stutter on a server that recorded fewer than 120.
 *
 * <p>Pure Java so the playback and the interpolation can be checked on a
 * server; the camera mixin only reads {@link #view()} each frame. Angles
 * interpolate the short way round, so a killer turning through 350° to 10°
 * sweeps 20° rather than 340° backwards.
 */
public final class KillcamPlayback {
    /** Six seconds, as the killcam buffer records. */
    public static final int DURATION_TICKS = 120;

    /** A camera pose. */
    public record View(double x, double y, double z, float yaw, float pitch) {
    }

    private final String killerName;
    private final String victimName;
    private final String weaponId;
    private final List<KillcamS2CPacket.Frame> frames;
    private int tick;
    private boolean active = true;

    public KillcamPlayback(KillcamS2CPacket packet) {
        if (packet == null) {
            throw new IllegalArgumentException("packet is required");
        }
        this.killerName = packet.killerName() == null ? "" : packet.killerName();
        this.victimName = packet.victimName() == null ? "" : packet.victimName();
        this.weaponId = packet.weaponId() == null ? "" : packet.weaponId();
        List<KillcamS2CPacket.Frame> sorted = new ArrayList<>(packet.frames() == null ? List.of() : packet.frames());
        sorted.sort(Comparator.comparingInt(KillcamS2CPacket.Frame::tick));
        this.frames = List.copyOf(sorted);
    }

    /** Advances one tick; playback ends on its own after six seconds. */
    public void advance() {
        if (!this.active) {
            return;
        }
        this.tick++;
        if (this.tick >= DURATION_TICKS) {
            this.tick = DURATION_TICKS;
            this.active = false;
        }
    }

    /** Ends the playback early (ESC). */
    public void skip() {
        this.tick = DURATION_TICKS;
        this.active = false;
    }

    public boolean active() {
        return this.active;
    }

    /** True when there is nothing to show. */
    public boolean empty() {
        return this.frames.isEmpty();
    }

    public int tick() {
        return this.tick;
    }

    public float progress() {
        return Math.max(0.0F, Math.min(1.0F, this.tick / (float) DURATION_TICKS));
    }

    public String killerName() {
        return this.killerName;
    }

    public String victimName() {
        return this.victimName;
    }

    public String weaponId() {
        return this.weaponId;
    }

    public List<KillcamS2CPacket.Frame> frames() {
        return this.frames;
    }

    /** The camera pose at the current tick. */
    public View view() {
        return viewAt(this.tick);
    }

    /** The camera pose at {@code at}, interpolating between recorded frames. */
    public View viewAt(float at) {
        if (this.frames.isEmpty()) {
            return null;
        }
        KillcamS2CPacket.Frame first = this.frames.get(0);
        if (at <= first.tick()) {
            return viewOf(first);
        }
        KillcamS2CPacket.Frame last = this.frames.get(this.frames.size() - 1);
        if (at >= last.tick()) {
            return viewOf(last);
        }
        for (int index = 1; index < this.frames.size(); index++) {
            KillcamS2CPacket.Frame next = this.frames.get(index);
            if (next.tick() < at) {
                continue;
            }
            KillcamS2CPacket.Frame previous = this.frames.get(index - 1);
            int span = next.tick() - previous.tick();
            float t = span <= 0 ? 1.0F : (at - previous.tick()) / span;
            if (t >= 1.0F) {
                // Land exactly on a recorded frame: use it rather than an extrapolated
                // equivalent angle (350 interpolated to 10 would otherwise read 370).
                return viewOf(next);
            }
            return new View(
                    lerp(previous.x(), next.x(), t),
                    lerp(previous.y(), next.y(), t),
                    lerp(previous.z(), next.z(), t),
                    previous.yaw() + shortestArc(previous.yaw(), next.yaw()) * t,
                    lerp(previous.pitch(), next.pitch(), t));
        }
        return viewOf(last);
    }

    private static View viewOf(KillcamS2CPacket.Frame frame) {
        return new View(frame.x(), frame.y(), frame.z(), frame.yaw(), frame.pitch());
    }

    private static double lerp(double from, double to, float t) {
        return from + (to - from) * t;
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    /** Degrees from {@code from} to {@code to} in (-180, 180]. */
    public static float shortestArc(float from, float to) {
        float delta = (to - from) % 360.0F;
        if (delta > 180.0F) {
            delta -= 360.0F;
        } else if (delta <= -180.0F) {
            delta += 360.0F;
        }
        return delta;
    }

    /** {@code cgm:assault_rifle} to {@code ASSAULT RIFLE} for the label. */
    public static String weaponLabel(String weaponId) {
        if (weaponId == null || weaponId.isBlank()) {
            return "";
        }
        String value = weaponId;
        int colon = value.indexOf(':');
        if (colon >= 0 && colon + 1 < value.length()) {
            value = value.substring(colon + 1);
        }
        return value.replace('_', ' ').toUpperCase();
    }
}
