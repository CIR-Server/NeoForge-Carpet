package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.world.CreativeContainerOpening;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderChestBlock.class)
public abstract class EnderChestBlock_creativeOpenContainerForciblyMixin {
    @WrapOperation(method = "useWithoutItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isRedstoneConductor(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"
    ))
    private boolean neoforgeCarpet$checkBlockAbove(BlockState cover, BlockGetter level, BlockPos pos,
                                                   Operation<Boolean> original, @Local(argsOnly = true) Player player) {
        return !CreativeContainerOpening.bypassesObstruction(player) && original.call(cover, level, pos);
    }
}
