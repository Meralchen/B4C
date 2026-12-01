package com.tacticalmc.client.render;

import com.tacticalmc.entity.DroneEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

/**
 * Draws the FPV drone with {@link DroneModel} and its own 64x64 skin. The shadow
 * is small because the drone hovers: a large blob under it would read as a ground
 * vehicle.
 */
@Environment(EnvType.CLIENT)
public class DroneRenderer extends MobEntityRenderer<DroneEntity, DroneModel> {
    private static final Identifier TEXTURE = new Identifier("tacticalmc", "textures/entity/drone.png");

    public DroneRenderer(EntityRendererFactory.Context context) {
        super(context, new DroneModel(context.getPart(TacticalEntityRenderers.DRONE_LAYER)), 0.3F);
    }

    @Override
    public Identifier getTexture(DroneEntity entity) {
        return TEXTURE;
    }
}
