package com.fpscraft.game;

import com.fpscraft.sound.FpsSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/**
 * The hostage: an invulnerable, silent, no-AI Villager named "Hostage" that
 * glows. It must be found, carried and extracted. All of this runs on the server.
 */
public class HostageManager {
    private VillagerEntity entity;
    private boolean taken;
    private boolean rescued;
    private boolean announced;
    private UUID carrier;
    private Vec3d dropPos;
    private int glowTicks;

    public boolean isTaken() {
        return taken;
    }

    public boolean isRescued() {
        return rescued;
    }

    public UUID carrier() {
        return carrier;
    }

    public void clearCarrier() {
        carrier = null;
    }

    public boolean isHostageEntity(net.minecraft.entity.Entity e) {
        return entity != null && entity == e;
    }

    public void spawn(ServerWorld world, Arena arena) {
        remove();
        resetState();
        spawnAt(world, Vec3d.ofCenter(arena.hostage));
    }

    private void spawnAt(ServerWorld world, Vec3d pos) {
        VillagerEntity v = EntityType.VILLAGER.create(world);
        if (v == null) return;
        v.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0f, 0f);
        v.setCustomName(Text.literal("Hostage"));
        v.setCustomNameVisible(true);
        v.setInvulnerable(true);
        v.setAiDisabled(true);
        v.setSilent(true);
        v.setGlowing(true);
        v.setPersistent();
        v.setHealth(v.getMaxHealth());
        world.spawnEntity(v);
        entity = v;
    }

    public void resetState() {
        taken = false;
        rescued = false;
        announced = false;
        carrier = null;
        dropPos = null;
        glowTicks = 0;
    }

    public void remove() {
        if (entity != null) {
            entity.discard();
            entity = null;
        }
    }

    public boolean onUse(ServerPlayerEntity player) {
        if (taken || rescued || entity == null) return false;
        if (player.squaredDistanceTo(entity) > 25.0) return false;
        GameManager gm = GameManager.get();
        if (gm == null || !gm.canPickupHostage(player)) return false;
        taken = true;
        carrier = player.getUuid();
        glowTicks = 2400;
        player.setGlowing(true);
        world(player).playSound(null, player.getX(), player.getY(), player.getZ(),
                FpsSounds.HOSTAGE_TAKEN, SoundCategory.PLAYERS, 1.0f, 1.0f);
        gm.broadcast("Hostage taken.");
        entity.discard();
        entity = null;
        return true;
    }

    /** Bot pickup: same objective rules, no player interaction needed. */
    public boolean pickupByBot(ServerWorld world, MatchPlayer bot) {
        if (taken || rescued || entity == null) return false;
        double d = Math.sqrt(Math.pow(bot.x() - entity.getX(), 2) + Math.pow(bot.z() - entity.getZ(), 2));
        if (d > 4.0) return false;
        taken = true;
        carrier = bot.id;
        announced = true;
        world.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                FpsSounds.HOSTAGE_TAKEN, SoundCategory.PLAYERS, 1.0f, 1.0f);
        entity.discard();
        entity = null;
        return true;
    }

    public void tick(ServerWorld world, GameManager gm) {
        if (rescued) return;
        if (!taken) {
            if (entity != null && !announced) {
                for (MatchPlayer mp : gm.allMatchPlayers()) {
                    if (mp.team != Team.ALPHA || !mp.alive) continue;
                    if (mp.player != null && mp.player.squaredDistanceTo(entity) <= 49.0) {
                        announced = true;
                        gm.broadcast("Hostage found.");
                        world.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                                FpsSounds.HOSTAGE_FOUND, SoundCategory.PLAYERS, 1.0f, 1.0f);
                        break;
                    }
                }
            }
            return;
        }
        if (carrier == null) return;
        MatchPlayer mp = gm.findByUuid(carrier);
        if (mp == null || !mp.alive) return;
        if (glowTicks > 0) {
            glowTicks--;
            if (glowTicks == 0 && mp.player != null) mp.player.setGlowing(false);
        }
        BlockPos ex = gm.arena().extraction;
        double dx = mp.x() - (ex.getX() + 0.5);
        double dz = mp.z() - (ex.getZ() + 0.5);
        if (Math.sqrt(dx * dx + dz * dz) <= gm.arena().extractionRadius) {
            rescued = true;
            if (mp.player != null) {
                mp.player.setGlowing(false);
                world.playSound(null, mp.player.getX(), mp.player.getY(), mp.player.getZ(),
                        FpsSounds.HOSTAGE_RESCUED, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            gm.broadcast("Hostage Rescued.");
            gm.checkRoundEndStatic();
        }
    }

    /** Called when the carrier dies: the hostage drops on the spot. */
    public void onCarrierDeath(ServerWorld world, Vec3d where) {
        if (!taken || rescued) return;
        taken = false;
        dropPos = where;
        carrier = null;
        announced = true;
        spawnAt(world, where);
    }

    public Vec3d dropPos() {
        return dropPos;
    }

    private static ServerWorld world(ServerPlayerEntity p) {
        return p.getServerWorld();
    }
}
