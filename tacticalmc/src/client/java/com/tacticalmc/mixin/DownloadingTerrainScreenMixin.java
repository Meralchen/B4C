package com.tacticalmc.mixin;

import com.tacticalmc.ui.loading.LoadingScreenController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla "Loading terrain..." drawing with the Tactical loading
 * screen while a match is being joined. The screen's own {@code tick} still
 * closes it when the terrain is ready, so the join sequence is untouched.
 */
@Mixin(DownloadingTerrainScreen.class)
public abstract class DownloadingTerrainScreenMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$renderLoading(
            DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingScreenController controller = LoadingScreenController.get();
        controller.enterLoadingPhase(MinecraftClient.getInstance());
        Screen screen = (Screen) (Object) this;
        if (controller.render(context, screen.width, screen.height, delta)) {
            ci.cancel();
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void tacticalmc$finishLoading(CallbackInfo ci) {
        LoadingScreenController.get().finish();
    }
}
