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
    private static Double podiumAngle;
    private static double podiumRadius = PodiumCamera.RADIUS;
    private static double podiumHeight = PodiumCamera.HEIGHT;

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
        if (podiumAngle == null) {
            choosePodiumPose(client, pos);
        }
        return PodiumCamera.orbitAt(pos.x, pos.y, pos.z, podiumTicks,
                PodiumCamera.CELEBRATION_TICKS, podiumAngle, podiumRadius, podiumHeight);
    }

    /**
     * Tries a ring of camera poses and keeps the first whose sightline to the
     * podium centre is not blocked. This is the per-map fallback that keeps a
     * yacht interior or chalet hillside from turning the celebration into a
     * wall shot.
     */
    private static void choosePodiumPose(MinecraftClient client, Vec3d centre) {
        double[] angles = {Math.PI / 2.0, Math.PI / 4.0, 3.0 * Math.PI / 4.0,
                0.0, Math.PI, -Math.PI / 4.0, 5.0 * Math.PI / 4.0};
        double[] radii = {7.0D, 10.0D, 13.0D};
        double[] heights = {4.5D, 7.0D, 10.0D};
        Vec3d target = centre.add(0.0D, PodiumCamera.LOOK_HEIGHT, 0.0D);
        for (double angle : angles) {
            for (double radius : radii) {
                for (double height : heights) {
                    Vec3d eye = new Vec3d(centre.x + Math.cos(angle) * radius,
                            centre.y + height, centre.z + Math.sin(angle) * radius);
                    BlockHitResult hit = client.world.raycast(new RaycastContext(eye, target,
                            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE,
                            client.player));
                    if (hit.getType() == HitResult.Type.MISS) {
                        podiumAngle = angle;
                        podiumRadius = radius;
                        podiumHeight = height;
                        return;
                    }
                }
            }
        }
        // No clear line at any sampled pose: stand off high and wide rather
        // than fixing a pose that is known to be inside geometry.
        podiumAngle = Math.PI / 2.0;
        podiumRadius = 14.0D;
        podiumHeight = 12.0D;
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
        podiumAngle = null;
        podiumRadius = PodiumCamera.RADIUS;
        podiumHeight = PodiumCamera.HEIGHT;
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
