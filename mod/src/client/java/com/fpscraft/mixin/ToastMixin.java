package com.fpscraft.mixin;

import com.fpscraft.client.CaptureHarness;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps vanilla toasts (tutorial, chat trust, social) out of captured frames. */
@Mixin(ToastManager.class)
public class ToastMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void fpscraft$hideToasts(DrawContext context, CallbackInfo ci) {
        if (CaptureHarness.captureMode()) ci.cancel();
    }
}
