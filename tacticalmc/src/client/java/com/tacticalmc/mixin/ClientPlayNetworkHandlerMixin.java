package com.tacticalmc.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Traces where the server puts the player. The capture run needs to know if a
 * spawn teleport arrived while the client had no player entity yet, because
 * such a packet is dropped and the client keeps the position from the join
 * packet.
 */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onPlayerPositionLook", at = @At("HEAD"))
    private void tacticalmc$traceTeleport(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        String player = client.player == null
                ? "no player"
                : String.format("%.1f %.1f %.1f", client.player.getX(),
                client.player.getY(), client.player.getZ());
        System.out.println(String.format("[SPAWN] teleport packet to %.1f %.1f %.1f player=%s",
                packet.getX(), packet.getY(), packet.getZ(), player));
    }
}
