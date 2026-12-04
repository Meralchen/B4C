package com.tacticalmc.client.hud;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.ClientUiSettings;
import com.tacticalmc.network.packet.s2c.ScoreboardS2CPacket;
import com.tacticalmc.ui.TacticalUiKit;
import com.tacticalmc.waypoint.WaypointMath;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The reference footage's oversized player names: a heavy, outlined team-tinted
 * label floating over every operator's head, readable across the map and drawn
 * over walls because it is a HUD element rather than a world label.
 *
 * <p>Teammates read cyan and enemies cream, the two colours the footage uses, and
 * the label shrinks and fades with range so a distant crowd does not turn into a
 * wall of text. Projection reuses {@link WaypointMath} with the frame's own
 * vertical field of view ({@link CameraProjection}), the same path the objective
 * pins take, so the label sits on the head at every resolution and FOV.
 *
 * <p>Only the Video UI draws these; the Native UI keeps the vanilla labels, which
 * {@code PlayerNametagMixin} stands down while this overlay is live.
 */
@Environment(EnvType.CLIENT)
public final class VideoNameTags {
    /** Own side, matching the footage's cyan operator names. */
    private static final int TEAMMATE = 0xFF74E6DC;
    /** Other side, the warm cream the footage uses for the enemy team. */
    private static final int ENEMY = 0xFFEFD9A8;
    /** No scoreboard row yet: neutral off-white rather than a wrong team colour. */
    private static final int UNKNOWN = 0xFFE8E8E8;
    /** The dark edge that makes the name readable over snow and sky. */
    private static final int OUTLINE = 0xF00A0E12;

    /** Label scale on top of the player, and the floor it shrinks to. */
    private static final float MAX_SCALE = 2.5F;
    private static final float MIN_SCALE = 1.0F;
    /** Scale lost per block of range. */
    private static final float SCALE_FALLOFF = 0.05F;
    /** Range where the fade starts and where the label is gone, in blocks. */
    private static final double FADE_START = 44.0D;
    private static final double FADE_END = 64.0D;
    /** How far above the top of the model the name floats. */
    private static final double HEAD_LIFT = 0.55D;
    /** Players this client lit with the glow outline, so they can be put back. */
    private static final Set<UUID> GLOWING = new HashSet<>();

    public static void register() {
        HudRenderCallback.EVENT.register(VideoNameTags::render);
    }

    /**
     * The footage's outlined operators: the client lights its own side with the
     * vanilla glow outline, which draws the silhouette the footage shows around a
     * teammate. Only teammates are lit, and only the players this client lit are
     * ever cleared again, so a hostage carrier's server-side glow is left alone.
     */
    public static void tickGlow(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            clearGlow(client);
            return;
        }
        boolean active = ClientUiSettings.video() && "LIVE".equals(ClientGameState.phase());
        Map<UUID, String> teams = teams(client);
        String localTeam = teams.get(client.player.getUuid());
        for (AbstractClientPlayerEntity other : client.world.getPlayers()) {
            UUID id = other.getUuid();
            boolean teammate = active && other != client.player && localTeam != null
                    && localTeam.equalsIgnoreCase(teams.get(id));
            if (teammate) {
                if (!other.isGlowing()) {
                    other.setGlowing(true);
                }
                GLOWING.add(id);
            } else if (GLOWING.remove(id) && other.isGlowing()) {
                other.setGlowing(false);
            }
        }
    }

    private static void clearGlow(MinecraftClient client) {
        if (client != null && client.world != null) {
            for (AbstractClientPlayerEntity other : client.world.getPlayers()) {
                if (GLOWING.remove(other.getUuid()) && other.isGlowing()) {
                    other.setGlowing(false);
                }
            }
        }
        GLOWING.clear();
    }

    private static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            return;
        }
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        if (!ClientUiSettings.video() || !"LIVE".equals(ClientGameState.phase())) {
            return;
        }
        Map<UUID, String> teams = teams(client);
        String localTeam = teams.get(client.player.getUuid());

        Camera camera = client.gameRenderer.getCamera();
        Vec3d eye = camera.getPos();
        double fov = CameraProjection.verticalFov();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        List<AbstractClientPlayerEntity> players = client.world.getPlayers();

        try (TacticalUiKit kit = TacticalUiKit.begin(context, width, height)) {
            TacticalUiKit.Canvas canvas = kit.canvas();
            for (AbstractClientPlayerEntity other : players) {
                if (other == client.player || other.isSpectator() || !other.isAlive()) {
                    continue;
                }
                Vec3d at = other.getLerpedPos(tickDelta)
                        .add(0.0D, other.getHeight() + HEAD_LIFT, 0.0D);
                double range = at.distanceTo(eye);
                if (range >= FADE_END) {
                    continue;
                }
                Vec3d cameraSpace = WaypointMath.toCameraSpace(at.subtract(eye),
                        camera.getYaw(), camera.getPitch());
                WaypointMath.ScreenPoint point = WaypointMath.project(cameraSpace, fov, width, height);
                if (point == null || !point.onScreen()) {
                    continue;
                }
                float alpha = TacticalUiKit.clamp01(
                        (float) ((FADE_END - range) / (FADE_END - FADE_START)));
                if (alpha <= 0.02F) {
                    continue;
                }
                float x = (point.x() - canvas.offsetX()) / canvas.scale();
                float y = (point.y() - canvas.offsetY()) / canvas.scale();
                float scale = Math.max(MIN_SCALE,
                        Math.min(MAX_SCALE, MAX_SCALE - (float) range * SCALE_FALLOFF));
                drawTag(kit, other.getGameProfile().getName(), x, y, scale,
                        colour(teams.get(other.getUuid()), localTeam), alpha);
            }
        }
    }

    /**
     * The footage's label: a faint wide glow, then a hard dark edge in eight
     * directions, then the name itself. The edge is what keeps it legible over
     * the chalet's snow, which is where the video's names are most visible.
     */
    private static void drawTag(TacticalUiKit kit, String name, float x, float y,
                                float scale, int colour, float alpha) {
        if (name == null || name.isBlank()) {
            return;
        }
        kit.textCentered(name, x, y, scale * 1.06F,
                TacticalUiKit.withAlpha(colour, alpha * 0.22F));
        int edge = TacticalUiKit.withAlpha(OUTLINE, alpha);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                kit.textCentered(name, x + dx * 1.6F, y + dy * 1.6F, scale, edge);
            }
        }
        kit.textCentered(name, x, y, scale, TacticalUiKit.withAlpha(colour, alpha));
    }

    /** Team of every player the scoreboard knows, by uuid. */
    private static Map<UUID, String> teams(MinecraftClient client) {
        Map<UUID, String> teams = new HashMap<>();
        ScoreboardS2CPacket board = ClientGameState.scoreboard();
        if (board == null) {
            return teams;
        }
        for (ScoreboardS2CPacket.Row row : board.rows()) {
            if (row.playerId() != null) {
                teams.put(row.playerId(), row.team());
            }
        }
        return teams;
    }

    private static int colour(String team, String localTeam) {
        if (team == null || localTeam == null || team.isBlank()) {
            return UNKNOWN;
        }
        return team.equalsIgnoreCase(localTeam) ? TEAMMATE : ENEMY;
    }

    private VideoNameTags() {
    }
}
