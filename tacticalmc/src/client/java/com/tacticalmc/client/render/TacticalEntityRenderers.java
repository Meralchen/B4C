package com.tacticalmc.client.render;

import com.tacticalmc.registry.ModRegistries;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.VillagerResemblingModel;
import net.minecraft.util.Identifier;

/**
 * Registers the two model layers and their renderers. Called once from the
 * client entrypoint, before any world is joined, because a renderer built
 * against an unregistered layer throws while the entity first renders.
 */
@Environment(EnvType.CLIENT)
public final class TacticalEntityRenderers {
    public static final EntityModelLayer HOSTAGE_LAYER =
            new EntityModelLayer(new Identifier("tacticalmc", "hostage"), "main");
    public static final EntityModelLayer DRONE_LAYER =
            new EntityModelLayer(new Identifier("tacticalmc", "drone"), "main");

    public static void register() {
        EntityModelLayerRegistry.registerModelLayer(HOSTAGE_LAYER,
                () -> TexturedModelData.of(VillagerResemblingModel.getModelData(), 64, 64));
        EntityModelLayerRegistry.registerModelLayer(DRONE_LAYER, DroneModel::getTexturedModelData);
        EntityRendererRegistry.register(ModRegistries.HOSTAGE, HostageRenderer::new);
        EntityRendererRegistry.register(ModRegistries.DRONE, DroneRenderer::new);
    }

    private TacticalEntityRenderers() {
    }
}
