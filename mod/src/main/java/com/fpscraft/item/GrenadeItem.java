package com.fpscraft.item;

import com.fpscraft.game.Gadget;
import com.fpscraft.game.GrenadeManager;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Frag and stun grenades. The server owns the fuse and the effect. */
public class GrenadeItem extends Item {
    private final Gadget gadget;

    public GrenadeItem(Gadget gadget) {
        super(new Item.Settings().maxCount(16));
        this.gadget = gadget;
    }

    public Gadget gadget() {
        return gadget;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) {
            return TypedActionResult.consume(stack);
        }
        if (user instanceof ServerPlayerEntity sp) {
            if (com.fpscraft.game.GameManager.get().canAct(sp)) {
                if (GrenadeManager.throwGrenade(sp, gadget)) {
                    if (!sp.getAbilities().creativeMode) stack.decrement(1);
                    sp.getItemCooldownManager().set(this, 8);
                    world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW,
                            SoundCategory.PLAYERS, 0.6f, 1.2f);
                }
            }
        }
        return TypedActionResult.consume(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal(gadget.display).formatted(Formatting.WHITE));
        tooltip.add(Text.literal(gadget == Gadget.FRAG ? "45 tick fuse, TNT damage" : "35 tick fuse, blind + nausea")
                .formatted(Formatting.DARK_GRAY));
    }
}
