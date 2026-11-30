package com.fpscraft.mixin;

import com.fpscraft.client.ClientGameState;
import com.fpscraft.item.GunItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shift-to-aim: FOV x0.55 while holding a gun. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void fpscraft$getFov(Camera camera, float tickDelta, boolean changingFov,
                                 CallbackInfoReturnable<Double> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (mc.player.isSneaking() && mc.player.getMainHandStack().getItem() instanceof GunItem
                && ClientGameState.hudVisible()) {
            cir.setReturnValue(cir.getReturnValue() * 0.55);
        }
    }
}
