package com.tacticalmc.client.render;

import com.tacticalmc.client.hud.Cinematics;
import com.tacticalmc.entity.BotEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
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
    /**
     * Name tag scale while the winners stand in the tight podium row: at the
     * vanilla size the tags of two players one block apart overlap by a third,
     * while the reference (f0108) shows labels that just fit over their owners.
     */
    private static final float PODIUM_LABEL_SCALE = 0.62F;

    public BotRenderer(EntityRendererFactory.Context context) {
        super(context, new PlayerEntityModel<>(context.getPart(EntityModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public Identifier getTexture(BotEntity entity) {
        return SKIN;
    }

    /**
     * The vanilla label is drawn at 0.025 blocks per pixel; during the
     * celebration the whole label is scaled around its own anchor point, so
     * the row reads like the reference frame and neighbouring names stay apart.
     */
    @Override
    protected void renderLabelIfPresent(BotEntity entity, Text text, MatrixStack matrices,
                                        VertexConsumerProvider vertexConsumers, int light) {
        if (!Cinematics.podiumActive()) {
            super.renderLabelIfPresent(entity, text, matrices, vertexConsumers, light);
            return;
        }
        float anchor = entity.getNameLabelHeight();
        matrices.push();
        matrices.translate(0.0F, anchor, 0.0F);
        matrices.scale(PODIUM_LABEL_SCALE, PODIUM_LABEL_SCALE, PODIUM_LABEL_SCALE);
        matrices.translate(0.0F, -anchor, 0.0F);
        super.renderLabelIfPresent(entity, text, matrices, vertexConsumers, light);
        matrices.pop();
    }
}
