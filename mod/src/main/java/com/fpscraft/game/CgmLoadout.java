package com.fpscraft.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * MrCrayfish's Gun Mod (Fabric port, mod id {@code cgm}) loadout.
 *
 * <p>Every class primary is a <em>constructed</em> weapon, the way the Gun
 * Workbench builds one in the video: a base gun plus attachments written into the
 * stack's {@code Attachments} compound. A Rifle with a Long Scope is the sniper
 * rifle; it is not a separate item, and the label on the stack says so.</p>
 *
 * <p>The class is a soft dependency: nothing here is referenced unless
 * {@code cgm} is loaded, and every lookup falls back to the built-in hitscan
 * guns when an item id is missing.</p>
 */
public final class CgmLoadout {
    public static final String MOD_ID = "cgm";
    private static Boolean loaded;

    public static boolean present() {
        if (loaded == null) loaded = FabricLoader.getInstance().isModLoaded(MOD_ID);
        return loaded;
    }

    /** A gun plus the attachments that were installed into it. */
    public record Gun(String item, String label, List<Attachment> attachments, String ammo, int fallbackMag) {
    }

    /** {@code slot} is CGM's own NBT key: Scope, Barrel, Stock or Under_Barrel. */
    public record Attachment(String slot, String item) {
    }

    public static final Gun PISTOL = new Gun("pistol", "Pistol", List.of(), "basic_bullet", 12);
    public static final Gun SHOTGUN = new Gun("shotgun", "Shotgun", List.of(), "shell", 6);

    public static Gun primary(GameClass gameClass) {
        return switch (gameClass) {
            case ASSAULT -> new Gun("assault_rifle", "Assault Rifle",
                    List.of(new Attachment("Scope", "short_scope"), new Attachment("Stock", "tactical_stock")),
                    "basic_bullet", 30);
            case RECON -> new Gun("rifle", "Rifle",
                    List.of(new Attachment("Scope", "medium_scope"), new Attachment("Stock", "light_stock")),
                    "advanced_bullet", 10);
            // The sniper is built, not shipped: Rifle + Long Scope + Weighted Stock.
            case SNIPER -> new Gun("rifle", "Sniper Rifle",
                    List.of(new Attachment("Scope", "long_scope"), new Attachment("Stock", "weighted_stock")),
                    "advanced_bullet", 10);
            case ASSASSIN -> new Gun("machine_pistol", "Machine Pistol",
                    List.of(new Attachment("Barrel", "silencer")), "basic_bullet", 20);
            case HEAVY -> new Gun("heavy_rifle", "Heavy Rifle",
                    List.of(new Attachment("Under_Barrel", "specialised_grip")), "advanced_bullet", 20);
        };
    }

    public static Gun secondary(GameClass gameClass) {
        return gameClass == GameClass.HEAVY ? SHOTGUN : PISTOL;
    }

    public static boolean available(Gun gun) {
        return present() && item(gun.item()) != Items.AIR;
    }

    /** Builds the ItemStack exactly as the attachment screen would leave it. */
    public static ItemStack stack(Gun gun, ResourceManager resources) {
        Item base = item(gun.item());
        if (base == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(base);
        NbtCompound tag = stack.getOrCreateNbt();
        NbtCompound attachments = new NbtCompound();
        for (Attachment attachment : gun.attachments()) {
            if (item(attachment.item()) == Items.AIR) continue;
            NbtCompound serialized = new NbtCompound();
            serialized.putString("id", MOD_ID + ":" + attachment.item());
            serialized.putByte("Count", (byte) 1);
            attachments.put(attachment.slot(), serialized);
        }
        if (!attachments.isEmpty()) tag.put("Attachments", attachments);
        tag.putInt("AmmoCount", magazine(resources, gun));
        stack.setCustomName(Text.literal(gun.label()));
        return stack;
    }

    public static ItemStack ammo(Gun gun, int count) {
        Item item = item(gun.ammo());
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    /** Base capacity from the mod's own datapack ({@code general.maxAmmo}). */
    public static int magazine(ResourceManager resources, Gun gun) {
        if (resources != null) {
            Optional<Resource> resource = resources.getResource(new Identifier(MOD_ID, "guns/" + gun.item() + ".json"));
            if (resource.isPresent()) {
                try (InputStreamReader reader = new InputStreamReader(resource.get().getInputStream(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    if (root.has("general") && root.getAsJsonObject("general").has("maxAmmo")) {
                        return Math.max(1, root.getAsJsonObject("general").get("maxAmmo").getAsInt());
                    }
                } catch (Exception ignored) {
                    // A broken or absent datapack entry falls back to the table below.
                }
            }
        }
        return gun.fallbackMag();
    }

    public static boolean isGun(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Identifier id = Registries.ITEM.getId(stack.getItem());
        return MOD_ID.equals(id.getNamespace());
    }

    /** The label shown on the HUD and in the kill feed for a held CGM stack. */
    public static String label(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        if (stack.hasCustomName()) return stack.getName().getString();
        return stack.getItem().getName().getString();
    }

    private static Item item(String path) {
        if (!present()) return Items.AIR;
        return Registries.ITEM.get(new Identifier(MOD_ID, path));
    }

    private CgmLoadout() {
    }
}
