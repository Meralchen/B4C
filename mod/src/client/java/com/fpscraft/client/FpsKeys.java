package com.fpscraft.client;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** R reloads, G deploys the drone. */
public final class FpsKeys {
    public static KeyBinding reload;
    public static KeyBinding drone;

    public static void register() {
        reload = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fpscraft.reload",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.fpscraft"));
        drone = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.fpscraft.drone",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.fpscraft"));
    }

    private FpsKeys() {
    }
}
