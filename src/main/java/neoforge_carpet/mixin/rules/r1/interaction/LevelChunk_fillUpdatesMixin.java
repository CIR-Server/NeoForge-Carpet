// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.r1.R1InteractionRules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * fillUpdates: while updates are suppressed, {@code LevelChunk.setBlockState} skips the
 * {@code onPlace}/{@code onRemove} block callbacks. The removal path keeps vanilla's own
 * due-diligence step (drop the block entity when the block changes) so suppressing callbacks does
 * not leave stale block entities behind - same as upstream.
 */
@Mixin(value = LevelChunk.class)
public class LevelChunk_fillUpdatesMixin {

    @WrapOperation(method = "setBlockState", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;onPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"
    ))
    private void onAdded(BlockState blockState, Level level, BlockPos pos, BlockState replaced, boolean moved, Operation<Void> original) {
        if (!R1InteractionRules.fillSkipUpdates()) {
            original.call(blockState, level, pos, replaced, moved);
        }
    }

    @WrapOperation(method = "setBlockState", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;onRemove(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"
    ))
    private void onRemovedBlock(BlockState blockState, Level level, BlockPos pos, BlockState replaced, boolean moved, Operation<Void> original) {
        if (R1InteractionRules.fillSkipUpdates()) {
            if (blockState.hasBlockEntity() && !blockState.is(replaced.getBlock())) {
                level.removeBlockEntity(pos);
            }
        } else {
            original.call(blockState, level, pos, replaced, moved);
        }
    }
}
