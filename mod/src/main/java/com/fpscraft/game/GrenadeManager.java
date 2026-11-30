package com.fpscraft.game;

import com.fpscraft.item.FpsItems;
import com.fpscraft.sound.FpsSounds;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/** Thrown grenades: the server owns the fuse, the explosion and every point of damage. */
public final class GrenadeManager {
    private static final List<Grenade> ACTIVE = new ArrayList<>();

    public static class Grenade {
        public final ItemEntity entity;
        public final Gadget gadget;
        public final UUID owner;
        public final Team team;
        public int fuse;

        Grenade(ItemEntity entity, Gadget gadget, UUID owner, Team team, int fuse) {
            this.entity = entity;
            this.gadget = gadget;
            this.owner = owner;
            this.team = team;
            this.fuse = fuse;
        }
    }

    public static boolean throwGrenade(ServerPlayerEntity player, Gadget gadget) {
        GameManager gm = GameManager.get();
        if (gm == null || !gm.canAct(player)) return false;
        ServerWorld world = player.getServerWorld();
        ItemStack stack = new ItemStack(FpsItems.grenade(gadget));
        ItemEntity entity = new ItemEntity(world, player.getX(), player.getEyeY() - 0.2, player.getZ(), stack);
        Vec3d look = player.getRotationVec(1.0f);
        entity.setVelocity(look.x * 0.85, look.y * 0.85 + 0.22, look.z * 0.85);
        entity.setPickupDelay(32767);
        world.spawnEntity(entity);
        ACTIVE.add(new Grenade(entity, gadget, player.getUuid(), gm.teamOf(player), gadget.fuseTicks));
        return true;
    }

    public static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        Iterator<Grenade> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Grenade g = it.next();
            if (!(g.entity.getWorld() instanceof ServerWorld world) || g.entity.isRemoved()) {
                it.remove();
                continue;
            }
            if (--g.fuse <= 0) {
                explode(world, g);
                it.remove();
            }
        }
    }

    private static void explode(ServerWorld world, Grenade g) {
        Vec3d p = g.entity.getPos();
        g.entity.discard();
        if (g.gadget == Gadget.FRAG) {
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 40, 2.0, 1.0, 2.0, 0.02);
            world.playSound(null, p.x, p.y, p.z, FpsSounds.FRAG_EXPLODE, SoundCategory.PLAYERS, 2.0f, 1.0f);
            GameManager.get().explosionDamage(world, p, g.owner, g.team, 6.0f, 42.0f);
        } else {
            world.spawnParticles(ParticleTypes.FLASH, p.x, p.y, p.z, 2, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 60, 0.4, 0.4, 0.4, 0.15);
            world.playSound(null, p.x, p.y, p.z, FpsSounds.STUN_BURST, SoundCategory.PLAYERS, 2.0f, 1.0f);
            GameManager.get().stunBurst(p, g.team);
        }
    }

    public static void clear() {
        for (Grenade g : ACTIVE) g.entity.discard();
        ACTIVE.clear();
    }

    private GrenadeManager() {
    }
}
