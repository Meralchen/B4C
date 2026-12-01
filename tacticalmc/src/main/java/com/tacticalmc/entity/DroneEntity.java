package com.tacticalmc.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The FPV drone. Task 02 registers it and gives it gravity-free hovering, an
 * owner link and a battery lifetime; the camera, controls and turret come from
 * Task 13, and its renderer from Task 13 as well.
 */
public class DroneEntity extends PathAwareEntity {
    private static final String OWNER_KEY = "Owner";
    private static final String LIFE_KEY = "LifeTicks";
    private static final int MAX_LIFE_TICKS = 20 * 120;

    @Nullable
    private UUID ownerUuid;
    private int lifeTicks;

    public DroneEntity(EntityType<? extends DroneEntity> entityType, World world) {
        super(entityType, world);
        this.setNoGravity(true);
    }

    public static DefaultAttributeContainer.Builder createDroneAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 6.0D)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.35D)
                .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.35D)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0D);
    }

    public void setOwner(PlayerEntity owner) {
        this.ownerUuid = owner.getUuid();
    }

    @Nullable
    public PlayerEntity getOwner() {
        if (this.ownerUuid == null) {
            return null;
        }
        return this.getWorld().getPlayerByUuid(this.ownerUuid);
    }

    public int getLifeTicks() {
        return this.lifeTicks;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) {
            return;
        }
        this.lifeTicks++;
        if (this.lifeTicks >= MAX_LIFE_TICKS) {
            this.discard();
            return;
        }
        this.setVelocity(this.getVelocity().x * 0.9D, 0.0D, this.getVelocity().z * 0.9D);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt(LIFE_KEY, this.lifeTicks);
        if (this.ownerUuid != null) {
            nbt.putUuid(OWNER_KEY, this.ownerUuid);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.lifeTicks = nbt.getInt(LIFE_KEY);
        if (nbt.containsUuid(OWNER_KEY)) {
            this.ownerUuid = nbt.getUuid(OWNER_KEY);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
