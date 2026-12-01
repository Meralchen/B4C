package com.tacticalmc.client.render;

import com.tacticalmc.entity.HostageEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.VillagerResemblingModel;
import net.minecraft.util.Identifier;

/**
 * The hostage is a bound villager, so it reuses the vanilla villager model and
 * skin: a civilian silhouette that reads instantly in a firefight.
 *
 * <p>The model layer is registered by {@link TacticalEntityRenderers} from
 * {@link VillagerResemblingModel#getModelData()}, so nothing here depends on the
 * villager's own renderer, which is typed to {@code VillagerEntity}.
 */
@Environment(EnvType.CLIENT)
public class HostageRenderer extends MobEntityRenderer<HostageEntity, VillagerResemblingModel<HostageEntity>> {
    private static final Identifier TEXTURE = new Identifier("textures/entity/villager/villager.png");

    public HostageRenderer(EntityRendererFactory.Context context) {
        super(context, new VillagerResemblingModel<>(context.getPart(TacticalEntityRenderers.HOSTAGE_LAYER)), 0.5F);
    }

    @Override
    public Identifier getTexture(HostageEntity entity) {
        return TEXTURE;
    }
}
