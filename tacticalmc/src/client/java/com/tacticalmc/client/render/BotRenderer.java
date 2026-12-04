package com.tacticalmc.client.render;

import com.tacticalmc.entity.BotEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;

/**
 * Draws a bot with the vanilla player model so a bot seat reads as a soldier,
 * not a zombie. The vanilla player layer is used directly; no custom model or
 * skin download is needed, and the team-coloured name tag carries the side.
 */
@Environment(EnvType.CLIENT)
public class BotRenderer extends LivingEntityRenderer<BotEntity, PlayerEntityModel<BotEntity>> {
    private static final Identifier SKIN =
            new Identifier("textures/entity/player/wide/steve.png");

    public BotRenderer(EntityRendererFactory.Context context) {
        super(context, new PlayerEntityModel<>(context.getPart(EntityModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public Identifier getTexture(BotEntity entity) {
        return SKIN;
    }
}
