package com.tacticalmc.network;

import com.tacticalmc.arena.Arena;
import com.tacticalmc.network.packet.s2c.IntroS2CPacket;

import java.util.ArrayList;
import java.util.List;

/** Converts an arena's authored camera poses into the packet the client plays. */
public final class IntroPacketBuilder {
    private IntroPacketBuilder() {
    }

    public static IntroS2CPacket build(Arena arena) {
        if (arena == null) {
            return null;
        }
        List<Arena.IntroPoint> points = arena.introPoints();
        if (points.size() < 2) {
            return null;
        }
        List<IntroS2CPacket.Pose> poses = new ArrayList<>(points.size());
        for (Arena.IntroPoint point : points) {
            poses.add(new IntroS2CPacket.Pose(point.x(), point.y(), point.z(),
                    point.yaw(), point.pitch()));
        }
        return new IntroS2CPacket(arena.id(), 80, poses);
    }
}
