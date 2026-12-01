package com.tacticalmc.mixin;

import com.tacticalmc.ui.loading.LoadingScreenController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Seeds the Tactical loading screen when the countdown hands the player to the
 * match server. The vanilla connect screen keeps all of its own behaviour; this
 * only records which match is being joined so the terrain screen can draw that
 * map instead of "Loading terrain...".
 */
@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    @Inject(method = "connect", at = @At("HEAD"))
    private static void tacticalmc$beginLoading(
            Screen parent,
            MinecraftClient client,
            ServerAddress address,
            ServerInfo info,
            boolean quickPlay,
            CallbackInfo ci) {
        LoadingScreenController.get().beginMatchJoin();
    }
}
