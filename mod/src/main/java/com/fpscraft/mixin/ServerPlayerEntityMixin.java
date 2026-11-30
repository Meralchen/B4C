package com.fpscraft.mixin;

import com.fpscraft.game.GameManager;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In a match nobody ever sees the vanilla death screen: a lethal hit is turned
 * into a round elimination (spectate + killcam) instead.
 */
@Mixin(ServerPlayerEntity.class)
public class ServerPlayerEntityMixin {
    @Inject(method = "onDeath", at = @At("HEAD"), cancellable = true)
    private void fpscraft$onDeath(DamageSource source, CallbackInfo ci) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;
        GameManager gm = GameManager.get();
        if (gm != null && gm.handleVanillaDeath(self, source)) {
            ci.cancel();
        }
    }
}
