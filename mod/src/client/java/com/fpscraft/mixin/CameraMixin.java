package com.fpscraft.mixin;

import com.fpscraft.client.CaptureHarness;
import com.fpscraft.client.ClientGameState;
import com.fpscraft.game.MatchState;
import com.fpscraft.net.HudPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recoil kick and the celebration orbit camera. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Inject(method = "update", at = @At("TAIL"))
    private void fpscraft$update(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView,
                                 float tickDelta, CallbackInfo ci) {
        if (ClientGameState.killcamTicks > 0 || ClientGameState.droneTicks > 0) return;

        // Capture-only: orbit the squad while the map card peels away.
        if (CaptureHarness.captureMode() && ClientGameState.phase() == MatchState.MAP_INTRO) {
            HudPayload intro = ClientGameState.hud;
            int ticks = intro == null ? 0 : intro.phaseTicks();
            MinecraftClient mc = MinecraftClient.getInstance();
            if (ticks >= 40 && mc.player != null && mc.world != null) {
                Vec3d center;
                if (intro.focusX() != 0 || intro.focusY() != 0 || intro.focusZ() != 0) {
                    center = new Vec3d(intro.focusX(), intro.focusY(), intro.focusZ());
                } else {
                    Vec3d p = mc.player.getPos();
                    Box box = new Box(p.x - 18, p.y - 5, p.z - 18, p.x + 18, p.y + 7, p.z + 18);
                    List<ZombieEntity> squad = mc.world.getEntitiesByClass(ZombieEntity.class, box, e -> true);
                    center = p;
                    if (!squad.isEmpty()) {
                        double sx = 0, sy = 0, sz = 0;
                        for (ZombieEntity z : squad) {
                            sx += z.getX();
                            sy += z.getY();
                            sz += z.getZ();
                        }
                        center = new Vec3d(sx / squad.size(), sy / squad.size(), sz / squad.size());
                    }
                }
                if (ticks >= 66) {
                    // Final intro beat: close on one of the squad's bots.
                    ZombieEntity nearest = null;
                    double best = 48 * 48;
                    for (ZombieEntity z : mc.world.getEntitiesByClass(ZombieEntity.class,
                            new Box(mc.player.getX() - 48, mc.player.getY() - 8, mc.player.getZ() - 48,
                                    mc.player.getX() + 48, mc.player.getY() + 12, mc.player.getZ() + 48), e -> true)) {
                        double d = z.squaredDistanceTo(mc.player);
                        if (d < best) {
                            best = d;
                            nearest = z;
                        }
                    }
                    if (nearest != null) {
                        setPos(nearest.getX() + 3.2, nearest.getY() + 1.7, nearest.getZ() + 3.2);
                        double nx = -3.2, ny = 1.2 - 1.7, nz = -3.2;
                        float nyaw = (float) (Math.toDegrees(Math.atan2(nz, nx)) - 90.0);
                        float npitch = (float) (-Math.toDegrees(Math.atan2(ny, Math.sqrt(nx * nx + nz * nz))));
                        setRotation(nyaw, npitch);
                        return;
                    }
                }
                double angle = -2.6 + (ticks - 40) * 0.030;
                double radius = 12.5;
                double cx = center.x + Math.cos(angle) * radius;
                double cz = center.z + Math.sin(angle) * radius;
                double cy = center.y + 5.0;
                setPos(cx, cy, cz);
                double dx = center.x - cx;
                double dy = center.y + 0.7 - cy;
                double dz = center.z - cz;
                float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
                setRotation(yaw, pitch);
                return;
            }
        }

        if (ClientGameState.phase() == MatchState.CELEBRATION) {
            HudPayload h = ClientGameState.hud;
            if (h != null && (h.focusX() != 0 || h.focusY() != 0 || h.focusZ() != 0)) {
                double angle = ClientGameState.localTicks * 0.012;
                double radius = 11.0;
                double x = h.focusX() + Math.cos(angle) * radius;
                double z = h.focusZ() + Math.sin(angle) * radius;
                double y = h.focusY() + 3.4;
                setPos(x, y, z);
                double dx = h.focusX() - x;
                double dy = h.focusY() + 1.0 - y;
                double dz = h.focusZ() - z;
                float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
                setRotation(yaw, pitch);
                return;
            }
        }

        if (ClientGameState.recoilPitch != 0f || ClientGameState.recoilYaw != 0f) {
            Camera self = (Camera) (Object) this;
            setRotation(self.getYaw() + ClientGameState.recoilYaw,
                    self.getPitch() - ClientGameState.recoilPitch);
        }
    }
}
