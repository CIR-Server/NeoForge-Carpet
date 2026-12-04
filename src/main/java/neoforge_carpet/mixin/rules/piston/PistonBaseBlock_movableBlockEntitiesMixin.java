// Adapted from Carpet: NeoForged's PistonBaseBlock_movableBEMixin (MIT).
package neoforge_carpet.mixin.rules.piston;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.piston.PistonBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlock_movableBlockEntitiesMixin {
    @Unique
    private static final String PUSH_REACTION =
            "Lnet/minecraft/world/level/block/state/BlockState;getPistonPushReaction()Lnet/minecraft/world/level/material/PushReaction;";

    @WrapOperation(method = "isPushable", at = @At(value = "INVOKE", target = PUSH_REACTION))
    private static PushReaction carpet$shulkerPushReaction(BlockState state, Operation<PushReaction> original,
                                                            @Local(argsOnly = true) Level level,
                                                            @Local(argsOnly = true) BlockPos pos,
                                                            @Local(argsOnly = true, ordinal = 0) Direction movement) {
        return PistonBlockEntities.pushReaction(level, pos, movement, state, original.call(state));
    }

    @WrapOperation(method = "triggerEvent", at = @At(value = "INVOKE", target = PUSH_REACTION))
    private PushReaction carpet$shulkerPullReaction(BlockState pulled, Operation<PushReaction> original,
                                                    @Local(argsOnly = true) Level level,
                                                    @Local(argsOnly = true) BlockPos pistonPos,
                                                    @Local(argsOnly = true) BlockState piston) {
        Direction facing = piston.getValue(PistonBaseBlock.FACING);
        return PistonBlockEntities.pushReaction(level, pistonPos.relative(facing, 2), facing.getOpposite(),
                pulled, original.call(pulled));
    }

    @WrapOperation(method = "isPushable", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;hasBlockEntity()Z"))
    private static boolean carpet$blocksPistonMovement(BlockState state, Operation<Boolean> original,
                                                       @Local(argsOnly = true) Level level,
                                                       @Local(argsOnly = true) BlockPos pos,
                                                       @Local(argsOnly = true, ordinal = 0) Direction movement) {
        return original.call(state) && !PistonBlockEntities.allowsMovement(level, pos, movement, state);
    }

    @WrapMethod(method = "moveBlocks")
    private boolean carpet$scopedCapture(Level level, BlockPos pos, Direction facing, boolean extending,
                                          Operation<Boolean> original) {
        return PistonBlockEntities.duringMove(() -> original.call(level, pos, facing, extending));
    }

    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/block/piston/MovingPistonBlock;newMovingBlockEntity"
                    + "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;ZZ)"
                    + "Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity carpet$carryBlockEntity(BlockPos destination, BlockState movingState, BlockState movedState,
                                                Direction facing, boolean extending, boolean sourcePiston,
                                                Operation<BlockEntity> original, @Local(argsOnly = true) Level level) {
        BlockEntity mover = original.call(destination, movingState, movedState, facing, extending, sourcePiston);
        if (level.isClientSide || !movedState.hasBlockEntity()
                || !level.getBlockState(destination).is(Blocks.MOVING_PISTON)
                || !(mover instanceof PistonBlockEntities.Carrier carrier)) {
            return mover;
        }
        Direction movement = extending ? facing : facing.getOpposite();
        BlockPos source = destination.relative(movement.getOpposite());
        if (PistonBlockEntities.allowsMovement(level, source, movement, movedState)) {
            BlockEntity entity = level.getBlockEntity(source);
            if (entity != null && entity.isValidBlockState(movedState)) {
                // Detach before vanilla replaces the old block so its contents are carried only once.
                carrier.carpet$setCarriedData(PistonBlockEntities.detach(level, entity, movedState));
            }
        }
        return mover;
    }
}
