package com.tacticalmc.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.Icons;
import net.minecraft.client.util.Window;
import net.minecraft.resource.ResourcePack;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GLFW on Wayland cannot set a window icon and reports it as an error, which
 * the game's error callback turns into a crash before the title screen opens.
 * The icon is decoration only, so it is skipped on Wayland; X11 keeps it.
 */
@Environment(EnvType.CLIENT)
@Mixin(Window.class)
public final class WindowMixin {
    @Inject(method = "setIcon", at = @At("HEAD"), cancellable = true)
    private void tacticalmc$skipIconOnWayland(ResourcePack pack, Icons icons, CallbackInfo ci) {
        if (GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_WAYLAND) {
            ci.cancel();
        }
    }

    private WindowMixin() {
    }
}
