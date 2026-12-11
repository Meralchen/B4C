package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.network.packet.s2c.KillcamS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Records the local player's last six seconds on the client, so the killcam
 * never depends on the server's replay. The server only keeps a replay for a
 * player kill, which left mob and fall deaths without a killcam; this ring
 * buffer holds the camera (eye position, yaw, pitch) and the figures near the
 * player once per tick, and the killcam plays that track back.
 *
 * <p>Pure client state: nothing is sent over the network, and a normal client
 * pays one sample per tick while it is alive in a live round.
 */
@Environment(EnvType.CLIENT)
public final class DeathCamRecorder {
    /** Six seconds at 20 ticks a second, the length the killcam overlay plays. */
    public static final int MAX_FRAMES = 120;
    /** Figures further away than this are not worth a name in a replay. */
    private static final double FIGURE_RANGE = 40.0D;
    private static final int MAX_FIGURES = 12;

    /** A figure near the player at the time of the sample, with its height as a name anchor. */
    public record Figure(String name, double x, double y, double z) {
    }

    private record Sample(KillcamS2CPacket.Frame frame, List<Figure> figures) {
    }

    private static final Deque<Sample> SAMPLES = new ArrayDeque<>();
    private static final Map<Integer, List<Figure>> PLAYBACK = new HashMap<>();
    private static int nextTick;

    /** One sample per tick while the local player is alive in a live round. */
    public static void tick(MinecraftClient client) {
        MatchStateS2CPacket match = ClientGameState.match();
        if (client.player == null || client.world == null || match == null
                || !"LIVE".equals(match.phase())) {
            return;
        }
        PlayerEntity player = client.player;
        if (player.isDead() || player.getHealth() <= 0.0F || player.isSpectator()) {
            return;
        }
        Vec3d eye = player.getEyePos();
        String item = player.getMainHandStack().isEmpty() ? ""
                : Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
        SAMPLES.addLast(new Sample(new KillcamS2CPacket.Frame(nextTick++, eye.x, eye.y, eye.z,
                player.getYaw(), player.getPitch(), player.getHealth(), item,
                player.isUsingItem(), player.handSwinging), figures(client, player)));
        while (SAMPLES.size() > MAX_FRAMES) {
            SAMPLES.removeFirst();
        }
    }

    private static List<Figure> figures(MinecraftClient client, PlayerEntity self) {
        List<Figure> found = new ArrayList<>(MAX_FIGURES);
        Box box = self.getBoundingBox().expand(FIGURE_RANGE);
        for (Entity entity : client.world.getOtherEntities(self, box)) {
            if (!(entity instanceof LivingEntity) || entity.isRemoved()) {
                continue;
            }
            String name = entity.getName().getString();
            if (name == null || name.isBlank()) {
                continue;
            }
            found.add(new Figure(name, entity.getX(),
                    entity.getY() + entity.getHeight() * 0.85D, entity.getZ()));
            if (found.size() >= MAX_FIGURES) {
                break;
            }
        }
        return List.copyOf(found);
    }

    /**
     * Starts a replay of the recorded track. Returns false when nothing was
     * recorded, which only happens if the player died before the first live
     * tick; the caller then falls back to the server replay.
     */
    public static boolean play(MinecraftClient client, String weaponId) {
        if (SAMPLES.isEmpty() || client.player == null) {
            return false;
        }
        String victim = client.player.getGameProfile().getName();
        String killer = "";
        LivingEntity attacker = client.player.getAttacker();
        if (attacker != null && attacker.getName() != null) {
            killer = attacker.getName().getString();
        }
        List<KillcamS2CPacket.Frame> frames = new ArrayList<>(SAMPLES.size());
        PLAYBACK.clear();
        int base = SAMPLES.peekFirst().frame().tick();
        for (Sample sample : SAMPLES) {
            KillcamS2CPacket.Frame frame = sample.frame();
            int tick = Math.max(0, frame.tick() - base);
            frames.add(new KillcamS2CPacket.Frame(tick, frame.x(), frame.y(), frame.z(),
                    frame.yaw(), frame.pitch(), frame.health(), frame.itemId(),
                    frame.aiming(), frame.firing()));
            PLAYBACK.put(tick, sample.figures());
        }
        Cinematics.startKillcam(new KillcamS2CPacket(killer, victim, weaponId,
                0, frames));
        return true;
    }

    /** The figures recorded at a playback tick, or null when the track has none. */
    public static List<Figure> figuresAt(int tick) {
        return PLAYBACK.get(tick);
    }

    public static void reset() {
        SAMPLES.clear();
        PLAYBACK.clear();
        nextTick = 0;
    }

    /** The playback interpolation steps between samples; the overlay asks for the same tick. */
    public static int clampTick(int tick) {
        return Math.max(0, Math.min(KillcamPlayback.DURATION_TICKS, tick));
    }

    private DeathCamRecorder() {
    }
}
