package com.fpscraft.item;

import com.fpscraft.game.WeaponStats;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * Ammo lives on the item stack as NBT (Mag / Reserve), which means vanilla item
 * sync carries it to the client for the HUD. Only the server writes these values.
 */
public final class Ammo {
    public static final String MAG = "Mag";
    public static final String RESERVE = "Reserve";
    public static final String NEXT_SHOT = "NextShot";
    public static final String RELOAD_END = "ReloadEnd";
    public static final String RELOAD_START = "ReloadStart";
    public static final String INIT = "FpsInit";

    public static boolean hasAmmoData(ItemStack stack) {
        return stack.hasNbt() && stack.getNbt().getBoolean(INIT);
    }

    public static void init(ItemStack stack, WeaponStats stats) {
        NbtCompound nbt = stack.getOrCreateNbt();
        if (!nbt.getBoolean(INIT)) {
            nbt.putBoolean(INIT, true);
            nbt.putInt(MAG, stats.magazine);
            nbt.putInt(RESERVE, stats.reserve);
            nbt.putInt(NEXT_SHOT, 0);
            nbt.putInt(RELOAD_END, 0);
            nbt.putInt(RELOAD_START, 0);
        }
    }

    public static int mag(ItemStack stack, WeaponStats stats) {
        if (!hasAmmoData(stack)) return stats.magazine;
        return stack.getNbt().getInt(MAG);
    }

    public static int reserve(ItemStack stack, WeaponStats stats) {
        if (!hasAmmoData(stack)) return stats.reserve;
        return stack.getNbt().getInt(RESERVE);
    }

    public static void setMag(ItemStack stack, int value) {
        stack.getOrCreateNbt().putInt(MAG, Math.max(0, value));
    }

    public static void setReserve(ItemStack stack, int value) {
        stack.getOrCreateNbt().putInt(RESERVE, Math.max(0, value));
    }

    public static boolean reloading(ItemStack stack, long now) {
        return stack.hasNbt() && stack.getNbt().getInt(RELOAD_END) > now;
    }

    public static int reloadEnd(ItemStack stack) {
        return stack.hasNbt() ? stack.getNbt().getInt(RELOAD_END) : 0;
    }

    public static int reloadStart(ItemStack stack) {
        return stack.hasNbt() ? stack.getNbt().getInt(RELOAD_START) : 0;
    }

    public static void beginReload(ItemStack stack, int now, int duration) {
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putInt(RELOAD_START, now);
        nbt.putInt(RELOAD_END, now + duration);
    }

    public static int nextShot(ItemStack stack) {
        return stack.hasNbt() ? stack.getNbt().getInt(NEXT_SHOT) : 0;
    }

    public static void setNextShot(ItemStack stack, int tick) {
        stack.getOrCreateNbt().putInt(NEXT_SHOT, tick);
    }

    /** Keeps a creative-menu stack stocked, and tops up a gun with no data. */
    public static void tickStack(ItemStack stack, World world, Entity holder, WeaponStats stats) {
        if (world.isClient) return;
        if (!hasAmmoData(stack)) init(stack, stats);
    }

    private Ammo() {
    }
}
