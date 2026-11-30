package com.fpscraft.item;

import com.fpscraft.game.Gadget;
import com.fpscraft.game.WeaponStats;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.EnumMap;
import java.util.Map;

/** Registers the firearms, the grenades and the creative tab. */
public final class FpsItems {
    private static final Map<WeaponStats, Item> GUNS = new EnumMap<>(WeaponStats.class);
    private static final Map<Gadget, Item> GRENADES = new EnumMap<>(Gadget.class);
    public static ItemGroup GROUP;

    public static void register() {
        for (WeaponStats stats : WeaponStats.values()) {
            GunItem item = new GunItem(stats);
            Registry.register(Registries.ITEM, new Identifier("fpscraft", stats.id), item);
            GUNS.put(stats, item);
        }
        for (Gadget gadget : Gadget.values()) {
            GrenadeItem item = new GrenadeItem(gadget);
            Registry.register(Registries.ITEM, new Identifier("fpscraft", gadget.itemId), item);
            GRENADES.put(gadget, item);
        }
        GROUP = Registry.register(Registries.ITEM_GROUP, new Identifier("fpscraft", "main"),
                FabricItemGroup.builder()
                        .displayName(Text.literal("FPS Craft"))
                        .icon(() -> new ItemStack(GUNS.get(WeaponStats.AK47)))
                        .entries((context, entries) -> {
                            for (WeaponStats stats : WeaponStats.values()) {
                                ItemStack stack = new ItemStack(GUNS.get(stats));
                                Ammo.init(stack, stats);
                                entries.add(stack);
                            }
                            for (Gadget gadget : Gadget.values()) {
                                entries.add(new ItemStack(GRENADES.get(gadget), gadget == Gadget.FRAG ? 3 : 2));
                            }
                            entries.add(new ItemStack(Items.OAK_PLANKS, 64));
                        })
                        .build());
    }

    public static Item gun(WeaponStats stats) {
        return GUNS.get(stats);
    }

    public static Item grenade(Gadget gadget) {
        return GRENADES.get(gadget);
    }

    private FpsItems() {
    }
}
