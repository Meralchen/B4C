package com.tacticalmc.loadout;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands a kit to a player: primary in slot 1, secondary in slot 2, the two
 * gadget stacks next, then the four plank stacks, with reserve ammo in the
 * inventory.
 *
 * <p>The order is fixed so the HUD and the hotbar agree: slot 0 is always the
 * primary, which is why the round controller can select it without looking at
 * the kit. Ammo beyond one stack is split by the item's own maximum stack size,
 * so a 90-round reserve becomes 64 + 26 rather than an invalid stack.
 */
public final class LoadoutService {
    /** Hotbar slot of the primary weapon. */
    public static final int SLOT_PRIMARY = 0;
    /** Hotbar slot of the secondary weapon. */
    public static final int SLOT_SECONDARY = 1;
    /** First gadget stack. */
    public static final int SLOT_GADGET_ONE = 2;
    /** Second gadget stack. */
    public static final int SLOT_GADGET_TWO = 3;
    /** First plank stack; the other three follow. */
    public static final int SLOT_PLANKS = 4;
    /** Primary, secondary, two gadgets and four plank stacks fill the hotbar. */
    public static final int HOTBAR_STACKS = SLOT_PLANKS + GameClass.PLANK_STACKS;

    /** Everything a kit hands out, in hotbar order followed by reserve ammo. */
    public static List<ItemStack> kit(GameClass gameClass) {
        GameClass resolved = gameClass == null ? GameClass.ASSAULT : gameClass;
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(CgmBridge.gun(resolved.primary()));
        stacks.add(CgmBridge.gun(resolved.secondary()));
        for (GameClass.GadgetStack gadget : resolved.gadgets()) {
            stacks.add(CgmBridge.grenade(gadget.gadget(), gadget.count()));
        }
        for (int index = 0; index < GameClass.PLANK_STACKS; index++) {
            stacks.add(CgmBridge.planks(GameClass.PLANK_COUNT));
        }
        stacks.addAll(reserve(resolved.primary()));
        stacks.addAll(reserve(resolved.secondary()));
        return stacks;
    }

    /** Replaces the player's inventory with the kit and selects the primary. */
    public static void apply(PlayerEntity player, GameClass gameClass) {
        if (player == null) {
            return;
        }
        clear(player);
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> stacks = kit(gameClass);
        int hotbar = 0;
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            if (hotbar < HOTBAR_STACKS) {
                inventory.setStack(hotbar++, stack);
            } else {
                inventory.insertStack(stack);
            }
        }
        inventory.selectedSlot = SLOT_PRIMARY;
        sync(player);
    }

    /** Empties the inventory, armour and offhand included, before a fresh kit. */
    public static void clear(PlayerEntity player) {
        if (player == null) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        inventory.clear();
        for (int slot = 0; slot < inventory.armor.size(); slot++) {
            inventory.armor.set(slot, ItemStack.EMPTY);
        }
        inventory.offHand.set(0, ItemStack.EMPTY);
        sync(player);
    }

    /** Reserve rounds split into legal stacks. */
    private static List<ItemStack> reserve(KitWeapon weapon) {
        List<ItemStack> stacks = new ArrayList<>();
        if (weapon == null || weapon.reserve() <= 0) {
            return stacks;
        }
        ItemStack sample = CgmBridge.ammo(weapon.ammoKey(), 1);
        if (sample.isEmpty()) {
            return stacks;
        }
        int perStack = Math.max(1, sample.getMaxCount());
        int remaining = weapon.reserve();
        while (remaining > 0) {
            int size = Math.min(perStack, remaining);
            stacks.add(CgmBridge.ammo(weapon.ammoKey(), size));
            remaining -= size;
        }
        return stacks;
    }

    /** Pushes the new inventory to a connected client; nothing to do for offline players. */
    private static void sync(PlayerEntity player) {
        if (player instanceof ServerPlayerEntity serverPlayer && serverPlayer.networkHandler != null) {
            serverPlayer.playerScreenHandler.syncState();
        }
    }

    private LoadoutService() {
    }
}
