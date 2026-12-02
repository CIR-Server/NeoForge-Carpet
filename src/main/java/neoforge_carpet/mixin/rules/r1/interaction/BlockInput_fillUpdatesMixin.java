// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.r1.R1InteractionRules;

import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * fillUpdates: while a structure block is placing with updates suppressed, skip the vanilla
 * "reshape the placed state to its neighbours" step of {@code BlockInput.place}. The
 * {@code /fill}, {@code /setblock} and {@code /clone} commands keep the vanilla step unless
 * something (the structure-block path) raised the suppression flag.
 */
@Mixin(BlockInput.class)
public class BlockInput_fillUpdatesMixin {

    @WrapOperation(method = "place", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;updateFromNeighbourShapes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"
    ))
    private BlockState postProcessStateProxy(BlockState state, LevelAccessor serverWorld, BlockPos blockPos, Operation<BlockState> original) {
        if (R1InteractionRules.fillSkipUpdates()) {
            return state;
        }
        return original.call(state, serverWorld, blockPos);
    }
}
