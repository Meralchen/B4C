package com.tacticalmc.item;

import com.tacticalmc.entity.DroneEntity;
import com.tacticalmc.registry.ModRegistries;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Deploys a drone above the user. Task 02 registers the item and its deploy
 * behaviour; Task 13 gates it behind the two-kill unlock and attaches the FPV
 * camera and turret controls.
 */
public class DroneControllerItem extends Item {
    private static final int DEPLOY_COOLDOWN_TICKS = 20 * 5;

    public DroneControllerItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient) {
            DroneEntity drone = ModRegistries.DRONE.create(world);
            if (drone == null) {
                return TypedActionResult.fail(stack);
            }
            drone.refreshPositionAndAngles(
                    user.getX(),
                    user.getY() + 2.0D,
                    user.getZ(),
                    user.getYaw(),
                    0.0F);
            drone.setOwner(user);
            world.spawnEntity(drone);
            user.getItemCooldownManager().set(this, DEPLOY_COOLDOWN_TICKS);
        }
        return TypedActionResult.success(stack, world.isClient);
    }
}
