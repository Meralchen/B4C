package com.tacticalmc.loadout;

import com.tacticalmc.config.ModConfigs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Optional;

/**
 * Resolves the CGM fork's items through the item registry and builds the stacks
 * the kits hand out.
 *
 * <p>Nothing in the mod's own classes is referenced: the ids come from
 * {@code ModConfigs.CgmItems}, every lookup goes through
 * {@code Registries.ITEM}, and anything missing — a different CGM build, an id a
 * config typo removed, {@code cgm:sniper_rifle} which this fork never ships — is
 * skipped instead of crashing the loadout. Attachment stacks are written the way
 * CGM reads them back: an {@code Attachments} compound holding one item NBT per
 * slot key, and the loaded rounds in {@code AmmoCount}.
 */
public final class CgmBridge {
    public static final String MOD_ID = "cgm";

    /** CGM's NBT keys, verified against the 1.4.20 fork's bytecode. */
    public static final String TAG_ATTACHMENTS = "Attachments";
    public static final String TAG_AMMO_COUNT = "AmmoCount";

    private static Boolean loaded;

    /** True when the CGM fork is loaded at all; item checks still decide per id. */
    public static boolean present() {
        if (loaded == null) {
            loaded = FabricLoader.getInstance().isModLoaded(MOD_ID);
        }
        return loaded;
    }

    /** The configured registry id behind a kit key, or null for an unknown key. */
    public static String id(String key) {
        if (key == null) {
            return null;
        }
        ModConfigs.CgmItems cgm = ModConfigs.get().cgm;
        return switch (key) {
            case "pistol" -> cgm.pistol;
            case "machinePistol" -> cgm.machinePistol;
            case "rifle" -> cgm.rifle;
            case "assaultRifle" -> cgm.assaultRifle;
            case "shotgun" -> cgm.shotgun;
            case "sniperRifle" -> cgm.sniperRifle;
            case "heavyRifle" -> cgm.heavyRifle;
            case "grenadeLauncher" -> cgm.grenadeLauncher;
            case "bazooka" -> cgm.bazooka;
            case "miniGun" -> cgm.miniGun;
            case "basicBullet" -> cgm.basicBullet;
            case "advancedBullet" -> cgm.advancedBullet;
            case "shell" -> cgm.shell;
            case "missile" -> cgm.missile;
            case "grenade" -> cgm.grenade;
            case "stunGrenade" -> cgm.stunGrenade;
            case "shortScope" -> cgm.shortScope;
            case "mediumScope" -> cgm.mediumScope;
            case "longScope" -> cgm.longScope;
            case "silencer" -> cgm.silencer;
            case "lightGrip" -> cgm.lightGrip;
            case "specialisedGrip" -> cgm.specialisedGrip;
            default -> null;
        };
    }

    /** The registered item behind a kit key; empty when CGM is absent or the id is unknown. */
    public static Optional<Item> item(String key) {
        if (!present()) {
            return Optional.empty();
        }
        String configured = id(key);
        if (configured == null) {
            return Optional.empty();
        }
        Identifier identifier = Identifier.tryParse(configured);
        if (identifier == null) {
            return Optional.empty();
        }
        Item item = Registries.ITEM.get(identifier);
        return item == Items.AIR ? Optional.empty() : Optional.of(item);
    }

    /** True for any item registered in CGM's namespace, so friendly-fire checks need no id list. */
    public static boolean isGun(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return MOD_ID.equals(Registries.ITEM.getId(stack.getItem()).getNamespace());
    }

    /**
     * Builds the constructed weapon: base item, attachments in their slots, a
     * full magazine and the kit's label as the stack name.
     *
     * @return the stack, or {@link ItemStack#EMPTY} when the base item is missing
     */
    public static ItemStack gun(KitWeapon weapon) {
        if (weapon == null) {
            return ItemStack.EMPTY;
        }
        Optional<Item> base = item(weapon.itemKey());
        if (base.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(base.get());
        NbtCompound attachments = new NbtCompound();
        for (KitWeapon.Attachment attachment : weapon.attachments()) {
            Optional<Item> attachmentItem = item(attachment.itemKey());
            if (attachmentItem.isEmpty()) {
                continue;
            }
            NbtCompound serialized = new NbtCompound();
            serialized.putString("id", Registries.ITEM.getId(attachmentItem.get()).toString());
            serialized.putByte("Count", (byte) 1);
            attachments.put(attachment.slot().nbtKey(), serialized);
        }
        NbtCompound tag = stack.getOrCreateNbt();
        if (!attachments.isEmpty()) {
            tag.put(TAG_ATTACHMENTS, attachments);
        }
        tag.putInt(TAG_AMMO_COUNT, weapon.magazine());
        stack.setCustomName(Text.literal(weapon.label()));
        return stack;
    }

    /** A stack of the kit's ammo item, or empty when that item is missing. */
    public static ItemStack ammo(String ammoKey, int count) {
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        Optional<Item> item = item(ammoKey);
        return item.map(value -> new ItemStack(value, count)).orElse(ItemStack.EMPTY);
    }

    /** A stack of frags or stuns. */
    public static ItemStack grenade(Gadget gadget, int count) {
        return gadget == null ? ItemStack.EMPTY : ammo(gadget.itemKey(), count);
    }

    /**
     * A display stack for a registry id the server offered in the loadout, so
     * the screen can draw the weapon's own model. Empty when the id is not an
     * item on this client.
     */
    public static ItemStack stackForId(String registryId) {
        if (registryId == null || registryId.isBlank()) {
            return ItemStack.EMPTY;
        }
        Identifier identifier = Identifier.tryParse(registryId.trim());
        if (identifier == null) {
            return ItemStack.EMPTY;
        }
        Item item = Registries.ITEM.get(identifier);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Rounds loaded in a gun stack; 0 for anything that is not a CGM gun. */
    public static int ammoCount(ItemStack stack) {
        if (!isGun(stack) || stack.getNbt() == null) {
            return 0;
        }
        return stack.getNbt().getInt(TAG_AMMO_COUNT);
    }

    /** The label the HUD and kill feed show: the kit name, or the item's own name. */
    public static String label(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        return stack.hasCustomName() ? stack.getName().getString() : stack.getItem().getName().getString();
    }

    private CgmBridge() {
    }
}
