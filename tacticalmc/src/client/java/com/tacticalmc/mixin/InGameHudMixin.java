package com.tacticalmc.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Takes down the two vanilla HUD pieces the tactical HUD replaces: the crosshair
 * (drawn by {@code TacticalHud} at the spec's 3 px arms and 2 px gap, with the
 * hit marker around it) and the hearts row (drawn from the player's real health
 * at the spec's x=549, y=681 with half-heart support).
 *
 * <p>Nothing else is touched, so the vanilla hotbar, item name and armour row
 * stay as the brief describes them.
 */
@Environment(EnvType.CLIENT)
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideCrosshair(DrawContext context, CallbackInfo info) {
        info.cancel();
    }

    @Inject(method = "renderHealthBar", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideHearts(DrawContext context, PlayerEntity player, int x, int y, int lines,
                                       int regeneratingHeartIndex, float maxHealth, int lastHealth,
                                       int health, int absorption, boolean blinking, CallbackInfo info) {
        info.cancel();
    }
}
