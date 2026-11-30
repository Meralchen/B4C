package com.fpscraft.game;

import com.fpscraft.item.Ammo;
import com.fpscraft.item.GunItem;
import com.fpscraft.sound.FpsSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;
import java.util.Optional;

/**
 * Hitscan, server-authoritative. The client sends an interact attempt (vanilla
 * right-click); everything that decides a hit - spread, occlusion, range, team,
 * headshot, damage, ammo - happens here.
 */
public final class GunServer {
    private static final float DEG = (float) (Math.PI / 180.0);

    public static void tryFire(ServerPlayerEntity player, GunItem gun, net.minecraft.item.ItemStack stack) {
        GameManager gm = GameManager.get();
        if (gm == null || !gm.canAct(player)) return;
        WeaponStats s = gun.stats();
        ServerWorld world = player.getServerWorld();
        int now = (int) world.getTime();
        Ammo.init(stack, s);

        if (Ammo.reloading(stack, now)) return;

        if (Ammo.mag(stack, s) <= 0) {
            if (now % 8 == 0) {
                world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), FpsSounds.EMPTY,
                        SoundCategory.PLAYERS, 0.7f, 1.4f);
            }
            if (Ammo.reserve(stack, s) > 0) reload(player, gun, stack);
            return;
        }

        NbtCompound nbt = stack.getOrCreateNbt();
        double acc = nbt.getDouble("FireAcc");
        int last = nbt.getInt("LastFire");
        long lastShotAt = gm.lastShotTick(player.getUuid());
        if (now - last > 2 || lastShotAt < now - 2) acc = 1.0;
        else acc += s.rpm / 1200.0;
        int shots = (int) Math.floor(acc);
        if (shots <= 0) {
            nbt.putDouble("FireAcc", acc);
            return;
        }
        acc -= shots;
        nbt.putDouble("FireAcc", acc);
        nbt.putInt("LastFire", now);
        gm.markShot(player.getUuid(), now);

        for (int i = 0; i < Math.min(shots, 2); i++) {
            if (Ammo.mag(stack, s) <= 0) break;
            fireOne(player, s, stack, world);
        }
    }

    private static void fireOne(ServerPlayerEntity player, WeaponStats s, net.minecraft.item.ItemStack stack,
                                ServerWorld world) {
        GameManager gm = GameManager.get();
        Ammo.setMag(stack, Ammo.mag(stack, s) - 1);

        MatchPlayer shooterMp = gm.findByUuid(player.getUuid());
        Vec3d start = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        boolean moving = player.getVelocity().horizontalLengthSquared() > 0.003;
        float spread = s.spread * (player.isSneaking() ? 0.55f : 1.0f) * (moving ? 1.6f : 1.0f);

        Vec3d hitPoint = null;
        Entity hitEntity = null;
        double bestDist = Double.MAX_VALUE;
        boolean headshot = false;

        for (int pellet = 0; pellet < s.pellets; pellet++) {
            float yaw = player.getYaw() + (float) world.random.nextGaussian() * spread * 0.5f;
            float pitch = player.getPitch() + (float) world.random.nextGaussian() * spread * 0.5f;
            Vec3d dir = Vec3d.fromPolar(pitch, yaw);
            Vec3d end = start.add(dir.multiply(s.range));

            BlockHitResult blockHit = world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE,
                    RaycastContext.FluidHandling.NONE, player));
            double wallDist = blockHit.getType() == HitResult.Type.BLOCK ? start.distanceTo(blockHit.getPos()) : s.range;

            Vec3d pelletPoint = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getPos() : end;
            Entity pelletEntity = null;
            boolean pelletHead = false;
            double pelletDist = wallDist;

            Box search = new Box(start, end).expand(1.0);
            List<Entity> candidates = world.getOtherEntities(player, search,
                    e -> e instanceof LivingEntity le && le.isAlive() && !le.isSpectator() && !le.isInvisible());
            for (Entity e : candidates) {
                MatchPlayer target = gm.matchPlayerFor(e);
                if (target == null || !target.alive || target.team == shooterMp.team) continue;
                Optional<Vec3d> hit = e.getBoundingBox().expand(0.08).raycast(start, end);
                if (hit.isEmpty()) continue;
                double d = start.distanceTo(hit.get());
                if (d < pelletDist && d < bestDist) {
                    pelletDist = d;
                    pelletEntity = e;
                    pelletPoint = hit.get();
                    pelletHead = hit.get().y > e.getY() + e.getHeight() * 0.72;
                }
            }

            if (pelletEntity != null) {
                hitPoint = pelletPoint;
                hitEntity = pelletEntity;
                bestDist = pelletDist;
                headshot = pelletHead;
            }

            // Tracer: a particle every 4 blocks out to 60.
            double tracerLen = Math.min(60.0, pelletPoint.distanceTo(start));
            for (double d = 4.0; d <= tracerLen; d += 4.0) {
                world.spawnParticles(ParticleTypes.END_ROD, start.x + dir.x * d, start.y + dir.y * d,
                        start.z + dir.z * d, 1, 0.0, 0.0, 0.0, 0.0);
            }

            if (pelletEntity != null) {
                MatchPlayer target = gm.matchPlayerFor(pelletEntity);
                float dmg = s.damage * (pelletHead ? s.headshotMultiplier : 1.0f);
                if (target != null) {
                    gm.applyHit(target, dmg, shooterMp, s.id, pelletHead);
                }
            }
        }

        // Muzzle flash, smoke and the shot itself.
        Vec3d muzzle = start.add(look.multiply(0.9));
        world.spawnParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.02, 0.02, 0.02, 0.0);
        world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 3, 0.05, 0.05, 0.05, 0.01);
        world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), FpsSounds.weapon(s),
                SoundCategory.PLAYERS, 1.0f, 1.0f);

        if (hitEntity != null) {
            com.fpscraft.net.FpsNet.sendHit(player, headshot);
            if (shooterMp != null) {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        headshot ? FpsSounds.HEADSHOT : FpsSounds.HIT, SoundCategory.PLAYERS, 0.5f,
                        headshot ? 1.4f : 1.0f);
            }
        }
    }

    public static void reload(ServerPlayerEntity player, GunItem gun, net.minecraft.item.ItemStack stack) {
        GameManager gm = GameManager.get();
        if (gm == null || !gm.canAct(player)) return;
        WeaponStats s = gun.stats();
        ServerWorld world = player.getServerWorld();
        int now = (int) world.getTime();
        Ammo.init(stack, s);
        if (Ammo.reloading(stack, now)) return;
        if (Ammo.mag(stack, s) >= s.magazine) return;
        if (Ammo.reserve(stack, s) <= 0) return;
        Ammo.beginReload(stack, now, s.reloadTicks());
        player.getItemCooldownManager().set(gun, s.reloadTicks());
        world.playSound(null, player.getX(), player.getEyeY(), player.getZ(), FpsSounds.RELOAD,
                SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    /** Finishes reloads and keeps ammo data alive for every participant. */
    public static void tickServer(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            for (Hand hand : Hand.values()) {
                net.minecraft.item.ItemStack stack = p.getStackInHand(hand);
                if (!(stack.getItem() instanceof GunItem gun)) continue;
                WeaponStats s = gun.stats();
                Ammo.init(stack, s);
                int now = (int) p.getServerWorld().getTime();
                int end = Ammo.reloadEnd(stack);
                if (end > 0 && now >= end) {
                    int mag = Ammo.mag(stack, s);
                    int reserve = Ammo.reserve(stack, s);
                    int take = Math.min(s.magazine - mag, reserve);
                    if (take > 0) {
                        Ammo.setMag(stack, mag + take);
                        Ammo.setReserve(stack, reserve - take);
                        p.getServerWorld().playSound(null, p.getX(), p.getEyeY(), p.getZ(), FpsSounds.RELOAD,
                                SoundCategory.PLAYERS, 0.7f, 1.25f);
                    }
                    stack.getOrCreateNbt().putInt(Ammo.RELOAD_END, 0);
                    stack.getOrCreateNbt().putInt(Ammo.RELOAD_START, 0);
                }
            }
        }
    }

    private GunServer() {
    }
}
