package com.tacticalmc.mixin;

import com.tacticalmc.client.ClientGameState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A death inside a B4C match must not open the vanilla death screen: the mod
 * answers the death with its killcam and its own spectator view, and a modal
 * "You Died / Respawn" covers both. Outside a match the screen is untouched.
 */
@Mixin(MinecraftClient.class)
public abstract class DeathScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$skipDeathScreenInMatch(Screen screen, CallbackInfo info) {
        if (screen instanceof DeathScreen) {
            System.out.println("[B4C] setScreen(DeathScreen) inMatchSession="
                    + ClientGameState.inMatchSession());
            if (ClientGameState.inMatchSession()) {
                info.cancel();
            }
        }
    }
}
