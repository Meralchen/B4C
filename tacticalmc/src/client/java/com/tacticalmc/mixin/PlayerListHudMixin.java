package com.tacticalmc.mixin;

import com.tacticalmc.client.ClientGameState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Takes down the vanilla TAB player list so the tactical TAB scoreboard is the
 * only panel on screen. The list key itself is still vanilla's, so holding TAB
 * is what shows either one — this only stops the vanilla one drawing first, and
 * only while a tactical match with a scoreboard is running, so the vanilla list
 * still works outside a match.
 */
@Environment(EnvType.CLIENT)
@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$hideVanillaList(DrawContext context, int scaledWindowWidth, Scoreboard scoreboard,
                                            ScoreboardObjective objective, CallbackInfo info) {
        if (ClientGameState.inMatch() && ClientGameState.scoreboard() != null) {
            info.cancel();
        }
    }
}
