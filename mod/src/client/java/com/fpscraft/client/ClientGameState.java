package com.fpscraft.client;

import com.fpscraft.game.MatchState;
import com.fpscraft.net.HudPayload;
import net.minecraft.entity.Entity;

/** Everything the client renders, written only by packets from the server. */
public final class ClientGameState {
    public static volatile HudPayload hud;

    public static int hitTicks;
    public static boolean hitHeadshot;

    public static int killcamTicks;
    public static int killcamEntityId = -1;
    public static String killcamName = "";
    public static int killcamTotal = 80;

    public static String notifyText = "";
    public static int notifyColor = 0xFFF4F4F4;
    public static int notifyTicks;
    public static int notifyTotal = 60;

    public static int droneTicks;
    public static int droneEntityId = -1;
    public static int droneTotal = 160;

    public static boolean forceScoreboard;
    public static boolean tabHeld;

    public static float recoilPitch;
    public static float recoilYaw;
    public static float muzzleFlash;

    public static long localTicks;

    public static MatchState phase() {
        HudPayload h = hud;
        return h == null ? MatchState.QUEUE : MatchState.byOrdinal(h.phase());
    }

    public static boolean inMatch() {
        MatchState p = phase();
        return p != MatchState.QUEUE;
    }

    public static boolean hudVisible() {
        MatchState p = phase();
        return p == MatchState.LIVE || p == MatchState.ROUND_END;
    }

    public static void clear() {
        hud = null;
        hitTicks = 0;
        killcamTicks = 0;
        killcamEntityId = -1;
        notifyTicks = 0;
        droneTicks = 0;
        droneEntityId = -1;
        recoilPitch = 0;
        recoilYaw = 0;
    }

    public static int myTeam() {
        return hud == null ? -1 : hud.myTeam();
    }

    public static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float x = t - 1f;
        return 1f + c3 * x * x * x + c1 * x * x;
    }

    public static Entity entityById(net.minecraft.client.MinecraftClient client, int id) {
        if (client.world == null || id < 0) return null;
        return client.world.getEntityById(id);
    }

    private ClientGameState() {
    }
}
