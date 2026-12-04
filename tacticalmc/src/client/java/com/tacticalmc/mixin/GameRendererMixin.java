package com.tacticalmc.mixin;

import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.client.ClientGameState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The first-person hand is not part of a flythrough or a podium shot. Remove
 * it while a cinematic owns the camera so the intro and celebration read as
 * third-person footage instead of a gun floating in frame.
 */
@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideCinematicHand(MatrixStack matrices, Camera camera, float tickDelta,
                                             CallbackInfo info) {
        if (Cinematics.podiumActive() || Cinematics.introActive() || ClientGameState.resultPhase()) {
            info.cancel();
        }
    }
}
