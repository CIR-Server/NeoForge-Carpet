package neoforge_carpet.mixin.rules.piston;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.piston.PistonBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelChunk.class)
abstract class LevelChunk_movableBlockEntitiesMixin {
    @Shadow @Final
    private Level level;

    @WrapOperation(method = {"setBlockState", "createBlockEntity"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/EntityBlock;newBlockEntity(Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity carpet$loadCarriedData(EntityBlock block, BlockPos pos, BlockState state,
                                               Operation<BlockEntity> original) {
        return PistonBlockEntities.initialize(level, pos, state, original.call(block, pos, state));
    }
}
