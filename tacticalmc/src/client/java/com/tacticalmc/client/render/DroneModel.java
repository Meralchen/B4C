package com.tacticalmc.client.render;

import com.tacticalmc.entity.DroneEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;

/**
 * The quadcopter's shape, built from cubes rather than an imported model: a
 * body, two through-arms and four flat rotor discs whose UVs sit in the
 * {@code drone.png} regions the asset script paints.
 *
 * <p>Only the rotors move, and only by spinning: the drone itself is placed and
 * turned by the entity renderer, so the model has no limb or walk animation.
 */
@Environment(EnvType.CLIENT)
public class DroneModel extends EntityModel<DroneEntity> {
    private static final String[] ROTOR_NAMES = {"rotor_north", "rotor_east", "rotor_south", "rotor_west"};

    private final ModelPart body;
    private final ModelPart armsAlongX;
    private final ModelPart armsAlongZ;
    private final ModelPart[] rotors;

    public DroneModel(ModelPart root) {
        this.body = root.getChild("body");
        this.armsAlongX = root.getChild("arm_x");
        this.armsAlongZ = root.getChild("arm_z");
        this.rotors = new ModelPart[ROTOR_NAMES.length];
        for (int index = 0; index < ROTOR_NAMES.length; index++) {
            this.rotors[index] = root.getChild(ROTOR_NAMES[index]);
        }
    }

    /** 64x64 skin: body at (0,0) 32x12, arms at (0,16) and (0,24), rotors at (40,16). */
    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("body",
                ModelPartBuilder.create().uv(0, 0).cuboid(-4.0F, -2.0F, -4.0F, 8.0F, 4.0F, 8.0F),
                ModelTransform.NONE);
        root.addChild("arm_x",
                ModelPartBuilder.create().uv(0, 16).cuboid(-9.0F, -0.5F, -0.5F, 18.0F, 1.0F, 1.0F),
                ModelTransform.NONE);
        root.addChild("arm_z",
                ModelPartBuilder.create().uv(0, 24).cuboid(-0.5F, -0.5F, -9.0F, 1.0F, 1.0F, 18.0F),
                ModelTransform.NONE);
        root.addChild("rotor_north",
                ModelPartBuilder.create().uv(40, 16).cuboid(-2.0F, -0.5F, -2.0F, 4.0F, 1.0F, 4.0F),
                ModelTransform.pivot(0.0F, 0.5F, -6.0F));
        root.addChild("rotor_east",
                ModelPartBuilder.create().uv(40, 16).cuboid(-2.0F, -0.5F, -2.0F, 4.0F, 1.0F, 4.0F),
                ModelTransform.pivot(6.0F, 0.5F, 0.0F));
        root.addChild("rotor_south",
                ModelPartBuilder.create().uv(40, 16).cuboid(-2.0F, -0.5F, -2.0F, 4.0F, 1.0F, 4.0F),
                ModelTransform.pivot(0.0F, 0.5F, 6.0F));
        root.addChild("rotor_west",
                ModelPartBuilder.create().uv(40, 16).cuboid(-2.0F, -0.5F, -2.0F, 4.0F, 1.0F, 4.0F),
                ModelTransform.pivot(-6.0F, 0.5F, 0.0F));
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public void setAngles(DroneEntity entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        for (ModelPart rotor : this.rotors) {
            rotor.yaw = animationProgress * 2.2F;
        }
        this.body.roll = (float) Math.sin(animationProgress * 0.15D) * 0.06F;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay,
                       float red, float green, float blue, float alpha) {
        this.body.render(matrices, vertices, light, overlay, red, green, blue, alpha);
        this.armsAlongX.render(matrices, vertices, light, overlay, red, green, blue, alpha);
        this.armsAlongZ.render(matrices, vertices, light, overlay, red, green, blue, alpha);
        for (ModelPart rotor : this.rotors) {
            rotor.render(matrices, vertices, light, overlay, red, green, blue, alpha);
        }
    }
}
