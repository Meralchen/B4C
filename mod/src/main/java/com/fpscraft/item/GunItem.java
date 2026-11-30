package com.fpscraft.item;

import com.fpscraft.game.WeaponStats;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * A hitscan firearm. Right mouse held calls use() every tick; the server decides
 * whether a shot actually leaves the barrel. The client only runs a prediction
 * hook (recoil/flash) that cannot influence the server.
 */
public class GunItem extends Item {
    /** Installed by the client initializer; null on a dedicated server. */
    public static Consumer<GunItem> clientUseHook;

    private final WeaponStats stats;

    public GunItem(WeaponStats stats) {
        super(new Item.Settings().maxCount(1));
        this.stats = stats;
    }

    public WeaponStats stats() {
        return stats;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) {
            if (clientUseHook != null) clientUseHook.accept(this);
            return TypedActionResult.consume(stack);
        }
        if (user instanceof ServerPlayerEntity sp) {
            com.fpscraft.game.GunServer.tryFire(sp, this, stack);
        }
        return TypedActionResult.consume(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        Ammo.tickStack(stack, world, entity, stats);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        int mag = Ammo.mag(stack, stats);
        int res = Ammo.reserve(stack, stats);
        tooltip.add(Text.literal(stats.display).formatted(Formatting.WHITE));
        tooltip.add(Text.literal(mag + " / " + res).formatted(Formatting.GRAY));
        tooltip.add(Text.literal(String.format("%.0f dmg  %d rpm  %.2fs reload", stats.damage, stats.rpm,
                stats.reloadSeconds)).formatted(Formatting.DARK_GRAY));
    }
}
