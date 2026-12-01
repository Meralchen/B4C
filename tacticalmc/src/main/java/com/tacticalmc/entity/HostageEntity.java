package com.tacticalmc.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * The hostage: a bound villager-like mob. Task 02 owns its registration and the
 * bound state; the escort, drop and instant-defeat rules are wired in Task 12.
 */
public class HostageEntity extends PathAwareEntity {
    private static final String BOUND_KEY = "Bound";

    private boolean bound = true;

    public HostageEntity(EntityType<? extends HostageEntity> entityType, World world) {
        super(entityType, world);
        this.setPersistent();
    }

    public static DefaultAttributeContainer.Builder createHostageAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0D)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.5D)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0D);
    }

    public boolean isBound() {
        return this.bound;
    }

    public void setBound(boolean bound) {
        this.bound = bound;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.bound && !this.getWorld().isClient) {
            this.getNavigation().stop();
            this.setVelocity(0.0D, this.getVelocity().y, 0.0D);
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean(BOUND_KEY, this.bound);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.bound = !nbt.contains(BOUND_KEY) || nbt.getBoolean(BOUND_KEY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashedBy(PlayerEntity player) {
        return false;
    }
}
