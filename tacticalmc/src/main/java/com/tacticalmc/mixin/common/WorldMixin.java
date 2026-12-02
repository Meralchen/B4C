package com.tacticalmc.mixin.common;

import com.tacticalmc.arena.ArenaInstance;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Feeds the arena damage journal. Every block write in the game passes through
 * here, so the check is kept to one static field read: outside a live round
 * {@link ArenaInstance#journalTarget()} is null and nothing else happens.
 *
 * <p>This is what lets an authored map be destructible for a round and still be
 * put back exactly as it was, without snapshotting a whole map up front.
 */
@Mixin(World.class)
public abstract class WorldMixin {
    /** The three-argument write the game and its commands actually call. */
    @Inject(
            method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z",
            at = @At("HEAD"))
    private void tacticalmc$recordBlockChange(BlockPos pos, BlockState state, int flags,
                                              CallbackInfoReturnable<Boolean> cir) {
        tacticalmc$record(pos);
    }

    /** The depth-limited overload, for callers that bypass the three-argument one. */
    @Inject(
            method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
            at = @At("HEAD"))
    private void tacticalmc$recordBlockChangeDeep(BlockPos pos, BlockState state, int flags, int maxUpdateDepth,
                                                  CallbackInfoReturnable<Boolean> cir) {
        tacticalmc$record(pos);
    }

    private void tacticalmc$record(BlockPos pos) {
        ArenaInstance target = ArenaInstance.journalTarget();
        if (target != null) {
            World world = (World) (Object) this;
            target.recordChange(world, pos, world.getBlockState(pos));
        }
    }
}
