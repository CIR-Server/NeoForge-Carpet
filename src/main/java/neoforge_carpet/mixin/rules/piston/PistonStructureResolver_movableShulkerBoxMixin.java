package neoforge_carpet.mixin.rules.piston;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.piston.PistonBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PistonStructureResolver.class)
abstract class PistonStructureResolver_movableShulkerBoxMixin {
    @Unique
    private static final String PUSH_REACTION =
            "Lnet/minecraft/world/level/block/state/BlockState;getPistonPushReaction()Lnet/minecraft/world/level/material/PushReaction;";

    @Shadow @Final
    private Level level;
    @Shadow @Final
    private BlockPos startPos;
    @Shadow @Final
    private Direction pushDirection;

    @WrapOperation(method = "resolve", at = @At(value = "INVOKE", target = PUSH_REACTION))
    private PushReaction carpet$firstBlockReaction(BlockState state, Operation<PushReaction> original) {
        return PistonBlockEntities.pushReaction(level, startPos, pushDirection, state, original.call(state));
    }

    @WrapOperation(method = "addBlockLine", at = @At(value = "INVOKE", target = PUSH_REACTION))
    private PushReaction carpet$followingBlockReaction(BlockState state, Operation<PushReaction> original,
                                                        @Local(ordinal = 1) BlockPos pos) {
        return PistonBlockEntities.pushReaction(level, pos, pushDirection, state, original.call(state));
    }
}
