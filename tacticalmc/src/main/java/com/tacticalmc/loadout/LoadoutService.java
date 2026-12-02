package com.tacticalmc.loadout;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
        return kit(gameClass, "", "");
    }

    /**
     * The kit with the player's picked guns. A blank or unresolvable slot falls
     * back to the class's own weapon, so the hotbar order never changes.
     */
    public static List<ItemStack> kit(GameClass gameClass, String primaryId, String secondaryId) {
        GameClass resolved = gameClass == null ? GameClass.ASSAULT : gameClass;
        KitWeapon primary = primary(resolved, primaryId);
        KitWeapon secondary = secondary(resolved, secondaryId);
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(CgmBridge.gun(primary));
        stacks.add(CgmBridge.gun(secondary));
        for (GameClass.GadgetStack gadget : resolved.gadgets()) {
            stacks.add(CgmBridge.grenade(gadget.gadget(), gadget.count()));
        }
        for (int index = 0; index < GameClass.PLANK_STACKS; index++) {
            stacks.add(CgmBridge.planks(GameClass.PLANK_COUNT));
        }
        stacks.addAll(reserve(primary));
        stacks.addAll(reserve(secondary));
        return stacks;
    }

    /**
     * The guns the loadout screen may offer as primaries: every primary the five
     * kits already use, once each by registry id, in class order. Reusing the
     * kits means the spec's magazine, reserve and attachments stay the numbers
     * behind every option.
     */
    public static List<String> primaryOptions() {
        return optionIds(true);
    }

    /** The guns the loadout screen may offer as secondaries, same rules. */
    public static List<String> secondaryOptions() {
        return optionIds(false);
    }

    /**
     * The same list for one class, with its own weapon first so a client that
     * always sends the first id sends the class default.
     */
    public static List<String> primaryOptions(GameClass gameClass) {
        return optionIds(gameClass, true);
    }

    public static List<String> secondaryOptions(GameClass gameClass) {
        return optionIds(gameClass, false);
    }

    /** The primary the player picked, or the class's own when the id is not offered. */
    public static KitWeapon primary(GameClass gameClass, String primaryId) {
        GameClass resolved = gameClass == null ? GameClass.ASSAULT : gameClass;
        return resolve(primaryId, resolved.primary(), true);
    }

    /** The secondary the player picked, or the class's own when the id is not offered. */
    public static KitWeapon secondary(GameClass gameClass, String secondaryId) {
        GameClass resolved = gameClass == null ? GameClass.ASSAULT : gameClass;
        return resolve(secondaryId, resolved.secondary(), false);
    }

    /** True when {@code id} is a primary this mod can hand out. */
    public static boolean isPrimary(String id) {
        return id != null && primaryOptions().contains(id.trim());
    }

    /** True when {@code id} is a secondary this mod can hand out. */
    public static boolean isSecondary(String id) {
        return id != null && secondaryOptions().contains(id.trim());
    }

    /**
     * Resolves a registry id to a kit weapon. The class's own weapon wins its
     * id, which is what keeps Recon on the M4A1 and Sniper on the AWP even
     * though both are the same {@code rifle} item with different attachments.
     */
    private static KitWeapon resolve(String id, KitWeapon fallback, boolean primary) {
        if (id == null || id.isBlank()) {
            return fallback;
        }
        String value = id.trim();
        if (value.equals(CgmBridge.id(fallback.itemKey()))) {
            return fallback;
        }
        for (GameClass gameClass : GameClass.values()) {
            KitWeapon candidate = primary ? gameClass.primary() : gameClass.secondary();
            if (value.equals(CgmBridge.id(candidate.itemKey()))) {
                return candidate;
            }
        }
        return fallback;
    }

    private static List<String> optionIds(boolean primary) {
        List<String> ids = new ArrayList<>();
        for (GameClass gameClass : GameClass.values()) {
            addOption(ids, primary ? gameClass.primary() : gameClass.secondary());
        }
        return List.copyOf(ids);
    }

    private static List<String> optionIds(GameClass gameClass, boolean primary) {
        GameClass resolved = gameClass == null ? GameClass.ASSAULT : gameClass;
        List<String> ids = new ArrayList<>();
        addOption(ids, primary ? resolved.primary() : resolved.secondary());
        for (GameClass other : GameClass.values()) {
            addOption(ids, primary ? other.primary() : other.secondary());
        }
        return List.copyOf(ids);
    }

    private static void addOption(List<String> ids, KitWeapon weapon) {
        String id = CgmBridge.id(weapon.itemKey());
        if (id != null && !id.isBlank() && !ids.contains(id)) {
            ids.add(id);
        }
    }

    /**
     * Replaces the player's inventory with the kit and selects the primary. The
     * guns come from the player's stored choice, so the pick made on the loadout
     * screen is what they spawn with.
     */
    public static void apply(PlayerEntity player, GameClass gameClass) {
        if (player == null) {
            return;
        }
        apply(player, gameClass, player.getUuid());
    }

    /** Applies a kit for a specific player id, used by tests and offline players. */
    public static void apply(PlayerEntity player, GameClass gameClass, UUID playerId) {
        if (player == null) {
            return;
        }
        LoadoutStore.Choice choice = LoadoutStore.choice(playerId, gameClass);
        clear(player);
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> stacks = kit(gameClass, choice.primaryId(), choice.secondaryId());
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
