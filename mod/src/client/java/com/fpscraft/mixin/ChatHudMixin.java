package com.fpscraft.mixin;

import com.fpscraft.client.CaptureHarness;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps vanilla chat lines (server feedback, join messages) out of captured frames. */
@Mixin(ChatHud.class)
public class ChatHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void fpscraft$hideChat(DrawContext context, int currentTick, int mouseX, int mouseY, CallbackInfo ci) {
        if (CaptureHarness.captureMode()) ci.cancel();
    }
}
