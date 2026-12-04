package com.tacticalmc.mixin;

import com.tacticalmc.client.ClientGameState;
import com.tacticalmc.client.ClientUiSettings;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stands the vanilla player label down while the Video UI draws its own oversized
 * names ({@code VideoNameTags}); without this both labels render on the same head.
 *
 * <p>Only players are affected, only in the Video UI, and only during a live
 * round, so item frames, mobs and every other vanilla label keep working, and a
 * Native UI client still gets the ordinary nametags. {@code require = 0} keeps a
 * future Minecraft signature change to a cosmetic duplicate rather than a crash
 * on world join.
 */
@Environment(EnvType.CLIENT)
@Mixin(EntityRenderer.class)
public abstract class PlayerNametagMixin {
    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true, require = 0)
    private void tacticalmc$hidePlayerLabel(Entity entity, Text text, MatrixStack matrices,
                                            VertexConsumerProvider vertexConsumers, int light,
                                            CallbackInfo info) {
        if (entity instanceof PlayerEntity
                && ClientUiSettings.video()
                && "LIVE".equals(ClientGameState.phase())) {
            info.cancel();
        }
    }
}
