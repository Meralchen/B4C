package com.fpscraft.net;

import net.minecraft.network.PacketByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * The single HUD snapshot the server sends. It carries only what the HUD needs:
 * phase, timers, scores, rosters, kill feed, objective and the big title. Each
 * player gets their own copy because "ROUND WON" depends on their side.
 */
public record HudPayload(
        int phase,
        int phaseTicks,
        int round,
        int timerSeconds,
        int alphaScore,
        int bravoScore,
        int alphaAlive,
        int bravoAlive,
        int myTeam,
        String myClass,
        boolean iWon,
        int winnerTeam,
        String mapName,
        String mode,
        String objective,
        String title,
        String subtitle,
        int titleTicks,
        boolean hostageTaken,
        String carrier,
        boolean droneReady,
        List<Row> alphaRows,
        List<Row> bravoRows,
        List<Feed> feed,
        List<Waypoint> waypoints,
        double focusX,
        double focusY,
        double focusZ
) {
    public record Row(String name, String kda, int score, int ping, boolean alive, boolean me, boolean bot) {
    }

    public record Feed(String killer, String victim, String weapon, boolean headshot, int killerTeam) {
    }

    /** A world marker drawn through walls, like the objective pin in the reference footage. */
    public record Waypoint(String label, double x, double y, double z, int kind) {
    }

    public void write(PacketByteBuf buf) {
        buf.writeVarInt(phase);
        buf.writeVarInt(phaseTicks);
        buf.writeVarInt(round);
        buf.writeVarInt(timerSeconds);
        buf.writeVarInt(alphaScore);
        buf.writeVarInt(bravoScore);
        buf.writeVarInt(alphaAlive);
        buf.writeVarInt(bravoAlive);
        buf.writeByte(myTeam);
        buf.writeString(myClass, 32);
        buf.writeBoolean(iWon);
        buf.writeByte(winnerTeam);
        buf.writeString(mapName, 64);
        buf.writeString(mode, 64);
        buf.writeString(objective, 128);
        buf.writeString(title, 128);
        buf.writeString(subtitle, 128);
        buf.writeVarInt(titleTicks);
        buf.writeBoolean(hostageTaken);
        buf.writeString(carrier, 32);
        buf.writeBoolean(droneReady);
        writeRows(buf, alphaRows);
        writeRows(buf, bravoRows);
        buf.writeVarInt(feed.size());
        for (Feed f : feed) {
            buf.writeString(f.killer(), 32);
            buf.writeString(f.victim(), 32);
            buf.writeString(f.weapon(), 24);
            buf.writeBoolean(f.headshot());
            buf.writeByte(f.killerTeam());
        }
        buf.writeVarInt(waypoints.size());
        for (Waypoint w : waypoints) {
            buf.writeString(w.label(), 32);
            buf.writeDouble(w.x());
            buf.writeDouble(w.y());
            buf.writeDouble(w.z());
            buf.writeByte(w.kind());
        }
        buf.writeDouble(focusX);
        buf.writeDouble(focusY);
        buf.writeDouble(focusZ);
    }

    private static void writeRows(PacketByteBuf buf, List<Row> rows) {
        buf.writeVarInt(rows.size());
        for (Row r : rows) {
            buf.writeString(r.name(), 32);
            buf.writeString(r.kda(), 16);
            buf.writeVarInt(r.score());
            buf.writeVarInt(r.ping());
            buf.writeBoolean(r.alive());
            buf.writeBoolean(r.me());
            buf.writeBoolean(r.bot());
        }
    }

    public static HudPayload read(PacketByteBuf buf) {
        int phase = buf.readVarInt();
        int phaseTicks = buf.readVarInt();
        int round = buf.readVarInt();
        int timerSeconds = buf.readVarInt();
        int alphaScore = buf.readVarInt();
        int bravoScore = buf.readVarInt();
        int alphaAlive = buf.readVarInt();
        int bravoAlive = buf.readVarInt();
        int myTeam = buf.readByte();
        String myClass = buf.readString(32);
        boolean iWon = buf.readBoolean();
        int winnerTeam = buf.readByte();
        String mapName = buf.readString(64);
        String mode = buf.readString(64);
        String objective = buf.readString(128);
        String title = buf.readString(128);
        String subtitle = buf.readString(128);
        int titleTicks = buf.readVarInt();
        boolean hostageTaken = buf.readBoolean();
        String carrier = buf.readString(32);
        boolean droneReady = buf.readBoolean();
        List<Row> alpha = readRows(buf);
        List<Row> bravo = readRows(buf);
        int feedCount = buf.readVarInt();
        List<Feed> feed = new ArrayList<>();
        for (int i = 0; i < feedCount; i++) {
            feed.add(new Feed(buf.readString(32), buf.readString(32), buf.readString(24), buf.readBoolean(),
                    buf.readByte()));
        }
        int waypointCount = buf.readVarInt();
        List<Waypoint> waypoints = new ArrayList<>();
        for (int i = 0; i < waypointCount; i++) {
            waypoints.add(new Waypoint(buf.readString(32), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readByte()));
        }
        double focusX = buf.readDouble();
        double focusY = buf.readDouble();
        double focusZ = buf.readDouble();
        return new HudPayload(phase, phaseTicks, round, timerSeconds, alphaScore, bravoScore, alphaAlive, bravoAlive,
                myTeam, myClass, iWon, winnerTeam, mapName, mode, objective, title, subtitle, titleTicks,
                hostageTaken, carrier,
                droneReady, alpha, bravo, feed, waypoints, focusX, focusY, focusZ);
    }

    private static List<Row> readRows(PacketByteBuf buf) {
        int n = buf.readVarInt();
        List<Row> rows = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            rows.add(new Row(buf.readString(32), buf.readString(16), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));
        }
        return rows;
    }
}
