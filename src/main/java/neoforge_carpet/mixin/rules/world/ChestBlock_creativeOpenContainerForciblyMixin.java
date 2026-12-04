package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.world.CreativeContainerOpening;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChestBlock.class)
public abstract class ChestBlock_creativeOpenContainerForciblyMixin {
    @Unique
    private static final ThreadLocal<GlobalPos> neoforgeCarpet$chestBeingOpened = new ThreadLocal<>();

    @WrapOperation(method = "useWithoutItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/ChestBlock;getMenuProvider(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/MenuProvider;"
    ))
    private MenuProvider neoforgeCarpet$scopeRightClick(ChestBlock chest, BlockState state, Level level, BlockPos pos,
                                                       Operation<MenuProvider> original, @Local(argsOnly = true) Player player) {
        boolean ignoreObstruction = CreativeContainerOpening.bypassesObstruction(player);
        GlobalPos previous = neoforgeCarpet$chestBeingOpened.get();
        if (!ignoreObstruction && previous == null) {
            return original.call(chest, state, level, pos);
        }

        // Carry the interaction context only across this menu-provider lookup.
        try {
            if (ignoreObstruction) {
                neoforgeCarpet$chestBeingOpened.set(GlobalPos.of(level.dimension(), pos.immutable()));
            } else {
                neoforgeCarpet$chestBeingOpened.remove();
            }
            return original.call(chest, state, level, pos);
        } finally {
            if (previous == null) {
                neoforgeCarpet$chestBeingOpened.remove();
            } else {
                neoforgeCarpet$chestBeingOpened.set(previous);
            }
        }
    }

    @ModifyArg(method = "getMenuProvider", index = 3, at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/ChestBlock;combine(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Z)Lnet/minecraft/world/level/block/DoubleBlockCombiner$NeighborCombineResult;"
    ))
    private boolean neoforgeCarpet$useUnblockedChestProvider(BlockState state, Level level, BlockPos pos,
                                                            boolean ignoreObstruction) {
        GlobalPos target = neoforgeCarpet$chestBeingOpened.get();
        return ignoreObstruction || target != null && target.dimension().equals(level.dimension()) && target.pos().equals(pos);
    }
}
