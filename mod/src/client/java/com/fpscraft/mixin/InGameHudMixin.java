package com.fpscraft.mixin;

import com.fpscraft.client.ClientGameState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The FPS HUD draws its own hearts, armour plates, hotbar and crosshair on the
 * 1280x720 canvas, so the vanilla ones are suppressed during a match to keep one
 * consistent scale at any window size.
 */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    private static boolean fpscraft$active() {
        return ClientGameState.hud != null;
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void fpscraft$statusBars(DrawContext context, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true)
    private void fpscraft$heldItemName(DrawContext context, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }

    @Inject(method = "renderHealthBar", at = @At("HEAD"), cancellable = true)
    private void fpscraft$health(DrawContext context, PlayerEntity player, int x, int y, int lines,
                                 int regeneratingHeartIndex, float maxHealth, int lastHealth, int health,
                                 int absorption, boolean blinking, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void fpscraft$hotbar(float tickDelta, DrawContext context, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void fpscraft$xp(DrawContext context, int x, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void fpscraft$crosshair(DrawContext context, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void fpscraft$effects(DrawContext context, CallbackInfo ci) {
        if (fpscraft$active()) ci.cancel();
    }
}
