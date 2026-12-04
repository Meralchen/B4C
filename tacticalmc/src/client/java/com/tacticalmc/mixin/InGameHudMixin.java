package com.tacticalmc.mixin;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.ClientUiSettings;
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
 * Owns every piece of the vanilla HUD the mod takes down. During a round it
 * removes the two pieces the tactical HUD replaces: the crosshair (drawn by
 * {@code TacticalHud} at the spec's 3 px arms and 2 px gap, with the hit marker
 * around it) and the hearts row (drawn from the player's real health at the
 * spec's x=549, y=681 with half-heart support).
 *
 * <p>Both are only cancelled while a tactical match is running, so a normal
 * world keeps the vanilla HUD. Nothing else is touched during a round, so the
 * vanilla hotbar, item name and armour row stay as the brief describes them.
 *
 * <p>Once the result owns the screen ({@code MATCH_END}, {@code CELEBRATION})
 * the rest of the in-game HUD is taken down as well: the hotbar, the status
 * bars (hearts, hunger, armour, air), the experience bar, the mount health and
 * the held item name. The result screen and the celebration are then the only
 * HUD drawn over the dimmed world, in either UI style.
 */
@Environment(EnvType.CLIENT)
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideCrosshair(DrawContext context, CallbackInfo info) {
        if (ClientGameState.inMatch() && !ClientUiSettings.video()) {
            info.cancel();
        }
    }

    @Inject(method = "renderHealthBar", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideHearts(DrawContext context, PlayerEntity player, int x, int y, int lines,
                                       int regeneratingHeartIndex, float maxHealth, int lastHealth,
                                       int health, int absorption, boolean blinking, CallbackInfo info) {
        if (ClientGameState.inMatch() && !ClientUiSettings.video()) {
            info.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideResultHotbar(float tickDelta, DrawContext context, CallbackInfo info) {
        // The Video UI draws the footage's own bottom-left hotbar and ammo panel,
        // so vanilla's centered one would sit under it twice. The result screen
        // takes it down in both styles.
        if (ClientGameState.resultPhase()
                || (ClientGameState.inMatch() && ClientUiSettings.video())) {
            info.cancel();
        }
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideResultStatusBars(DrawContext context, CallbackInfo info) {
        if (ClientGameState.resultPhase()
                || (ClientGameState.inMatch() && ClientUiSettings.video())) {
            info.cancel();
        }
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideResultExperienceBar(DrawContext context, int x, CallbackInfo info) {
        if (ClientGameState.resultPhase()) {
            info.cancel();
        }
    }

    @Inject(method = "renderMountHealth", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideResultMountHealth(DrawContext context, CallbackInfo info) {
        if (ClientGameState.resultPhase()) {
            info.cancel();
        }
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideResultItemName(DrawContext context, CallbackInfo info) {
        if (ClientGameState.resultPhase()) {
            info.cancel();
        }
    }
}
