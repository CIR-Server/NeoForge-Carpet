// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.r1.R1InteractionRules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * fillUpdates, {@code Level} half.
 *
 * <p>In 1.21.1 {@code markAndNotifyBlock} guards its shape-update tail with
 * {@code (flags & 16) != 0} (UPDATE_KNOWN_SHAPE). Upstream rewrites that constant to {@code -1}
 * while updates are suppressed, which makes any non-zero update flag take the "known shape" fast
 * path; the explicit {@code blockUpdated call} is skipped at the same time. Only one constant 16
 * exists in the method (verified with javap), so the modify applies to that guard only.</p>
 */
@Mixin(Level.class)
public abstract class Level_fillUpdatesMixin {

    @ModifyConstant(method = "markAndNotifyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;II)V",
            constant = @Constant(intValue = 16))
    private int addFillUpdatesInt(int original) {
        if (R1InteractionRules.fillSkipUpdates()) {
            return -1;
        }
        return original;
    }

    @WrapOperation(method = "markAndNotifyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;II)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;blockUpdated(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V"
            ))
    private void updateNeighborsMaybe(Level level, BlockPos pos, Block block, Operation<Void> original) {
        if (!R1InteractionRules.fillSkipUpdates()) {
            original.call(level, pos, block);
        }
    }
}
