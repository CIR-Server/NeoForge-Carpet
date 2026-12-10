// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.api.BlockPistonBehaviourInterface;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets {@link BlockPistonBehaviourInterface} blocks decide piston stickiness.
 *
 * <p>1.21.1 {@code addBlockLine} calls {@code canStickTo} twice (front-to-back then back-to-front)
 * and {@code addBranchingBlocks} does the same; the first call of each pair is replaced with the
 * block's own {@code isStickyToNeighbor} answer and the second is neutralised, exactly like
 * upstream (verified against the 1.21.1 bytecode: ordinals 0/1 in both methods).</p>
 */
@Mixin(PistonStructureResolver.class)
public class PistonStructureResolver_customStickyMixin {

    @Shadow
    @Final
    private Level level;
    @Shadow
    @Final
    private Direction pushDirection;

    @WrapOperation(
            method = "addBlockLine",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/state/BlockState;canStickTo(Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    ordinal = 0))
    private boolean neoforgeCarpet$addBlockLineStickyToNeighbor(
            BlockState behindState, BlockState state, Operation<Boolean> original,
            @Local(ordinal = 1) BlockPos behindPos) {
        if (behindState.getBlock() instanceof BlockPistonBehaviourInterface behaviourInterface) {
            return behaviourInterface.isStickyToNeighbor(
                    this.level,
                    behindPos.relative(this.pushDirection),
                    behindState,
                    behindPos,
                    state,
                    this.pushDirection.getOpposite(),
                    this.pushDirection);
        }
        return original.call(behindState, state);
    }

    @WrapOperation(
            method = "addBlockLine",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/state/BlockState;canStickTo(Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    ordinal = 1))
    private boolean neoforgeCarpet$dropSecondBlockLineCheck(
            BlockState state, BlockState behindState, Operation<Boolean> original) {
        return true;
    }

    @WrapOperation(
            method = "addBranchingBlocks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/state/BlockState;canStickTo(Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    ordinal = 0))
    private boolean neoforgeCarpet$addBranchingStickyToNeighbor(
            BlockState neighborState, BlockState state, Operation<Boolean> original,
            @Local(argsOnly = true) BlockPos pos,
            @Local(ordinal = 1) BlockPos neighborPos,
            @Local Direction direction) {
        if (state.getBlock() instanceof BlockPistonBehaviourInterface behaviourInterface) {
            return behaviourInterface.isStickyToNeighbor(
                    this.level, pos, state, neighborPos, neighborState, direction, this.pushDirection);
        }
        return original.call(neighborState, state);
    }

    @WrapOperation(
            method = "addBranchingBlocks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/state/BlockState;canStickTo(Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    ordinal = 1))
    private boolean neoforgeCarpet$dropSecondBranchingCheck(
            BlockState state, BlockState neighborState, Operation<Boolean> original) {
        return true;
    }
}
