package com.fpscraft.client;

import com.fpscraft.item.GunItem;
import net.minecraft.client.MinecraftClient;

/**
 * The only client-side prediction in the mod: camera kick, muzzle flash and
 * crosshair bloom. None of it can influence a hit - the server decides those.
 */
public final class ClientEffects {
    public static void onGunUse(GunItem gun) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        float recoil = gun.stats().recoil;
        ClientGameState.recoilPitch += recoil * 0.35f;
        ClientGameState.recoilYaw += (float) (client.player.getRandom().nextGaussian() * recoil * 0.12f);
        ClientGameState.muzzleFlash = 1.0f;
    }

    public static void tick() {
        ClientGameState.localTicks++;
        ClientGameState.recoilPitch *= 0.72f;
        ClientGameState.recoilYaw *= 0.72f;
        if (Math.abs(ClientGameState.recoilPitch) < 0.01f) ClientGameState.recoilPitch = 0;
        if (Math.abs(ClientGameState.recoilYaw) < 0.01f) ClientGameState.recoilYaw = 0;
        ClientGameState.muzzleFlash *= 0.55f;
        if (ClientGameState.hitTicks > 0) ClientGameState.hitTicks--;
        if (ClientGameState.notifyTicks > 0) ClientGameState.notifyTicks--;
    }

    private ClientEffects() {
    }
}
