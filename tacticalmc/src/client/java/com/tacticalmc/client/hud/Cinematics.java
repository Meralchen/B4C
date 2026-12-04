package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.hud.PodiumCamera;
import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.KillcamRequestC2SPacket;
import com.tacticalmc.network.packet.s2c.IntroS2CPacket;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Runs the two cinematics on the client: the killcam the server sends when the
 * local player dies, and the celebration camera once a match is decided.
 *
 * <p>A dead player asks for the replay once per round (the server answers with
 * the killer's last six seconds), and the playback then advances a tick at a
 * time; the camera mixin reads its pose every frame. During CELEBRATION the
 * local player has already been moved to the podium, so orbiting their position
 * orbits the podium. Leaving the phase, dying again or a new round resets the
 * counters.
 */
@Environment(EnvType.CLIENT)
public final class Cinematics {
    private static KillcamPlayback killcam;
    private static IntroPlayback intro;
    private static float podiumTicks;
    private static int requestedRound = -1;
    private static int introCardTicks = -1;

    public static void startKillcam(KillcamS2CPacket packet) {
        if (packet == null || packet.frames() == null || packet.frames().isEmpty()) {
            killcam = null;
            return;
        }
        killcam = new KillcamPlayback(packet);
    }

    public static KillcamPlayback killcam() {
        return killcam;
    }

    /** Starts the smooth pre-round camera path sent with the map intro. */
    public static void startIntro(IntroS2CPacket packet) {
        intro = IntroPlayback.of(packet);
        introCardTicks = 0;
    }

    public static boolean introActive() {
        return intro != null && intro.active();
    }

    public static IntroPlayback.View introView() {
        return intro == null ? null : intro.view();
    }

        /** One client tick: ask for a replay when dead, advance playback, run the podium clock. */
    public static void tick(MinecraftClient client) {
        requestIfDead(client);
        if (intro != null) {
            intro.advance();
            if (!intro.active()) {
                intro = null;
            }
        }
        if ("MAP_INTRO".equals(ClientGameState.phase())) {
            introCardTicks = introCardTicks < 0 ? 0 : introCardTicks + 1;
        } else {
            introCardTicks = -1;
        }
        if (killcam != null) {
            killcam.advance();
            if (!killcam.active()) {
                killcam = null;
            }
        }
        if ("CELEBRATION".equals(ClientGameState.phase())) {
            podiumTicks += 1.0F;
        } else {
            podiumTicks = 0.0F;
        }
    }

    /** The celebration camera orbits while the phase lasts and no killcam is playing. */
    public static boolean podiumActive() {
        return killcam == null && "CELEBRATION".equals(ClientGameState.phase());
    }

    public static PodiumCamera.Orbit podiumOrbit(MinecraftClient client) {
        if (client == null || client.player == null) {
            return null;
        }
        Vec3d pos = client.player.getPos();
        return PodiumCamera.orbit(pos.x, pos.y, pos.z, podiumTicks, PodiumCamera.CELEBRATION_TICKS);
    }

    public static float podiumTicks() {
        return podiumTicks;
    }

    /** Ticks into the 4 s map-intro card, or -1 outside MAP_INTRO. */
    public static int introCardTicks() {
        return introCardTicks;
    }

    public static void reset() {
        killcam = null;
        intro = null;
        podiumTicks = 0.0F;
        introCardTicks = -1;
        requestedRound = -1;
    }

    /**
     * Asks for the killcam once per round while the local player is dead or
     * spectating a live round; the server answers with the recorded replay.
     */
    private static void requestIfDead(MinecraftClient client) {
        MatchStateS2CPacket match = ClientGameState.match();
        if (client.player == null || client.getNetworkHandler() == null || match == null
                || !"LIVE".equals(match.phase())) {
            requestedRound = -1;
            return;
        }
        PlayerEntity player = client.player;
        boolean dead = player.isSpectator() || player.isDead() || player.getHealth() <= 0.0F;
        if (!dead || killcam != null || requestedRound == match.round()) {
            return;
        }
        requestedRound = match.round();
        ClientPacketHandler.send(new KillcamRequestC2SPacket(match.round()));
    }

    private Cinematics() {
    }
}
