package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.hud.PodiumCamera;
import com.tacticalmc.network.ClientPacketHandler;
import com.tacticalmc.network.packet.c2s.KillcamRequestC2SPacket;
import com.tacticalmc.network.packet.s2c.IntroS2CPacket;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.PodiumS2CPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;

/**
 * Runs the two cinematics on the client: the killcam the server sends when the
 * local player dies, and the celebration camera once a match is decided.
 *
 * <p>A dead player asks for the replay once per round (the server answers with
 * the killer's last six seconds), and the playback then advances a tick at a
 * time; the camera mixin reads its pose every frame. During CELEBRATION the
 * server sends the authored six-seat row, and the orbit is centred on that row,
 * not on the local player's seat in it. Leaving the phase, dying again or a new
 * round resets the counters.
 */
@Environment(EnvType.CLIENT)
public final class Cinematics {
    private static KillcamPlayback killcam;
    /** Killer name from the server's death packet, for the local replay. */
    private static String killcamKiller = "";
    private static int killcamKillerRound = -1;
    private static IntroPlayback intro;
    private static float podiumTicks;
    private static int requestedRound = -1;
    private static int introCardTicks = -1;
    private static PodiumCamera.Pose podiumPose;
    private static PodiumS2CPacket podiumRow;

    /** The server's authored six-seat row; null until a celebration starts. */
    public static void setPodium(PodiumS2CPacket packet) {
        podiumRow = packet;
        podiumPose = null;
    }

    public static void startKillcam(KillcamS2CPacket packet) {
        if (packet == null) {
            return;
        }
        if (packet.killerName() != null && !packet.killerName().isEmpty()) {
            killcamKiller = packet.killerName();
            killcamKillerRound = packet.round();
        }
        if (packet.frames() == null || packet.frames().isEmpty()) {
            // The death packet without frames only carries the name; the
            // client's own replay keeps playing.
            return;
        }
        killcam = new KillcamPlayback(packet);
    }

    /** The killer for the running killcam, empty when the server sent none. */
    public static String killcamKiller() {
        return killcamKiller;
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
        DeathCamRecorder.tick(client);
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
        // The server's row is authoritative; a missing packet falls back to the
        // local player only so a stale client still renders something sane.
        Vec3d centre = podiumRow == null ? client.player.getPos()
                : new Vec3d(podiumRow.centerX(), podiumRow.centerY(), podiumRow.centerZ());
        double halfWidth = podiumRow == null ? 2.5D : podiumRow.halfWidth();
        if (podiumPose == null) {
            podiumPose = PodiumCamera.choose(centre.x, centre.y, centre.z, halfWidth,
                    (eyeX, eyeY, eyeZ, targetX, targetY, targetZ) ->
                            sightlineClear(client, eyeX, eyeY, eyeZ, targetX, targetY, targetZ));
        }
        return PodiumCamera.orbitAt(centre.x, centre.y, centre.z, podiumTicks,
                PodiumCamera.CELEBRATION_TICKS, podiumPose.angle(),
                podiumPose.radius(), podiumPose.height());
    }

    /** True only when the eye is outside blocks and the sightline reaches its target. */
    private static boolean sightlineClear(MinecraftClient client, double eyeX, double eyeY,
                                          double eyeZ, double targetX, double targetY,
                                          double targetZ) {
        BlockPos eye = BlockPos.ofFloored(eyeX, eyeY, eyeZ);
        if (!client.world.getBlockState(eye).getCollisionShape(client.world, eye).isEmpty()) {
            return false;
        }
        BlockPos eyeHead = eye.up();
        if (!client.world.getBlockState(eyeHead).getCollisionShape(client.world, eyeHead).isEmpty()) {
            return false;
        }
        Vec3d from = new Vec3d(eyeX, eyeY, eyeZ);
        Vec3d to = new Vec3d(targetX, targetY, targetZ);
        BlockHitResult hit = client.world.raycast(new RaycastContext(from, to,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE,
                client.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    public static float podiumTicks() {
        return podiumTicks;
    }

    /** Ticks into the 4 s map-intro card, or -1 outside MAP_INTRO. */
    public static int introCardTicks() {
        return introCardTicks;
    }

    public static void reset() {
        DeathCamRecorder.reset();
        killcam = null;
        killcamKiller = "";
        killcamKillerRound = -1;
        intro = null;
        podiumTicks = 0.0F;
        introCardTicks = -1;
        requestedRound = -1;
        podiumPose = null;
        podiumRow = null;
    }

    /**
     * Asks for the killcam once per round while the local player is dead or
     * spectating, including ROUND_END: the last death of a round happens in the
     * same tick as the result, and its killcam must still play (the footage
     * shows one at 8:30, right before the winners stage).
     */
    private static void requestIfDead(MinecraftClient client) {
        MatchStateS2CPacket match = ClientGameState.match();
        if (client.player == null || client.getNetworkHandler() == null || match == null
                || !("LIVE".equals(match.phase()) || "ROUND_END".equals(match.phase()))) {
            requestedRound = -1;
            return;
        }
        PlayerEntity player = client.player;
        boolean dead = player.isSpectator() || player.isDead() || player.getHealth() <= 0.0F;
        if (!dead || killcam != null || requestedRound == match.round()) {
            return;
        }
        requestedRound = match.round();
        if (killcamKillerRound != match.round()) {
            killcamKiller = "";
        }
        // The client's own six seconds are the killcam: they exist after every
        // death, including a mob or a fall, and need no server replay. The
        // server request stays as a fallback when nothing was recorded.
        if (DeathCamRecorder.play(client, "")) {
            return;
        }
        ClientPacketHandler.send(new KillcamRequestC2SPacket(match.round()));
    }

    private Cinematics() {
    }
}
