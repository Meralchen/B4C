package com.tacticalmc.mixin;

import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.hud.KillcamPlayback;
import com.tacticalmc.hud.PodiumCamera;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Points the camera at the killcam frame or the podium orbit after the vanilla
 * camera update has run, so nothing else in the pipeline fights it: the player's
 * own position, eye height and game mode are untouched, only the rendered pose
 * changes.
 *
 * <p>With no cinematic active the vanilla camera stands.
 */
@Environment(EnvType.CLIENT)
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Inject(method = "update", at = @At("TAIL"))
    private void tacticalmc$cinematicPose(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                          boolean inverseView, float tickDelta, CallbackInfo info) {
        KillcamPlayback killcam = Cinematics.killcam();
        if (killcam != null && killcam.active()) {
            KillcamPlayback.View view = killcam.view();
            if (view != null) {
                this.setPos(view.x(), view.y(), view.z());
                this.setRotation(view.yaw(), view.pitch());
            }
            return;
        }
        if (Cinematics.introActive()) {
            com.tacticalmc.client.hud.IntroPlayback.View intro = Cinematics.introView();
            if (intro != null) {
                this.setPos(intro.x(), intro.y(), intro.z());
                this.setRotation(intro.yaw(), intro.pitch());
            }
            return;
        }
        if (!Cinematics.podiumActive()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        PodiumCamera.Orbit orbit = Cinematics.podiumOrbit(client);
        if (orbit != null) {
            this.setPos(orbit.x(), orbit.y(), orbit.z());
            this.setRotation(orbit.yaw(), orbit.pitch());
        }
    }
}
