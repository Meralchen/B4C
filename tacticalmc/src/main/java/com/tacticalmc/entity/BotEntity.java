package com.tacticalmc.entity;

import com.tacticalmc.match.Team;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A real bot squadmate: a player-model combatant that paths over the arena it
 * was spawned in, picks an enemy, closes to melee range and can be damaged and
 * killed like any other living entity.
 *
 * <p>The round controller owns its team, enemy rule and objective point. The
 * entity only acts on them, so there is still one roster authority and no
 * second team assignment. Bots are persistent and silent; they do not use a
 * fake player connection or a synthetic hit path.
 */
public class BotEntity extends PathAwareEntity {
    private static final double FOLLOW_RANGE = 24.0D;
    private static final int RETARGET_TICKS = 10;
    private static final int ATTACK_COOLDOWN_TICKS = 30;
    private static final float ATTACK_DAMAGE = 2.0F;

    private Team team = Team.ALPHA;
    private Predicate<LivingEntity> enemyTest = entity -> false;
    private Vec3d objective;
    private Consumer<BotEntity> deathListener;
    private int retargetCooldown;
    private int attackCooldown;

    public BotEntity(EntityType<? extends BotEntity> entityType, World world) {
        super(entityType, world);
        this.setPersistent();
        this.setSilent(true);
        this.setCanPickUpLoot(false);
    }

    public static DefaultAttributeContainer.Builder createBotAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0D)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.26D)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, FOLLOW_RANGE);
    }

    public Team team() {
        return this.team;
    }

    public void setTeam(Team team) {
        this.team = team == null ? Team.ALPHA : team;
    }

    public void setEnemyTest(Predicate<LivingEntity> enemyTest) {
        this.enemyTest = enemyTest == null ? entity -> false : enemyTest;
    }

    public Vec3d objective() {
        return this.objective;
    }

    public void setObjective(Vec3d objective) {
        this.objective = objective;
    }

    public void setDeathListener(Consumer<BotEntity> deathListener) {
        this.deathListener = deathListener;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) {
            return;
        }
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }
        if (this.retargetCooldown > 0) {
            this.retargetCooldown--;
        } else {
            this.retargetCooldown = RETARGET_TICKS;
            this.retarget();
        }

        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || !this.enemyTest.test(target))) {
            this.setTarget(null);
            target = null;
        }
        if (target != null) {
            this.getLookControl().lookAt(target, 30.0F, 30.0F);
            if (this.squaredDistanceTo(target) > 4.0D) {
                this.getNavigation().startMovingTo(target, 1.0D);
            } else {
                this.getNavigation().stop();
                if (this.attackCooldown <= 0) {
                    this.tryAttack(target);
                    this.attackCooldown = ATTACK_COOLDOWN_TICKS;
                }
            }
            return;
        }
        if (this.objective != null && this.getNavigation().isIdle()) {
            this.getNavigation().startMovingTo(this.objective.x, this.objective.y, this.objective.z, 0.8D);
        }
    }

    /** Picks the nearest enemy player or bot inside the follow range. */
    private void retarget() {
        List<LivingEntity> candidates = this.getWorld().getEntitiesByClass(
                LivingEntity.class,
                this.getBoundingBox().expand(FOLLOW_RANGE),
                entity -> entity != this && entity.isAlive() && this.enemyTest.test(entity));
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : candidates) {
            double distance = this.squaredDistanceTo(candidate);
            if (distance < nearestDistance) {
                nearest = candidate;
                nearestDistance = distance;
            }
        }
        this.setTarget(nearest);
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!this.getWorld().isClient && this.deathListener != null) {
            this.deathListener.accept(this);
        }
        super.onDeath(source);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashedBy(PlayerEntity player) {
        return false;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("B4CTeam", this.team.name());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("B4CTeam")) {
            try {
                this.team = Team.valueOf(nbt.getString("B4CTeam"));
            } catch (IllegalArgumentException ignored) {
                this.team = Team.ALPHA;
            }
        }
    }
}
