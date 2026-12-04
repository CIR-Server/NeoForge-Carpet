package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.world.CreativeContainerOpening;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShulkerBoxBlock.class)
public abstract class ShulkerBoxBlock_creativeOpenContainerForciblyMixin {
    @WrapOperation(method = "useWithoutItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/ShulkerBoxBlock;canOpen(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/ShulkerBoxBlockEntity;)Z"
    ))
    private boolean neoforgeCarpet$allowBlockedLid(BlockState state, Level level, BlockPos pos, ShulkerBoxBlockEntity box,
                                                   Operation<Boolean> original, @Local(argsOnly = true) Player player) {
        return CreativeContainerOpening.bypassesObstruction(player) || original.call(state, level, pos, box);
    }
}
