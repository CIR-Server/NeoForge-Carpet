package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.GantryBlocks;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Second guard for protected gantry/scaffolding blocks broken through Create's
 * generic BlockHelper path (not every break path goes through the drill base
 * behaviour). The block is removed without its item consumer.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.utility.BlockHelper", remap = false)
abstract class CreateBlockHelperGantryDropMixin {
    @Inject(method = "destroyBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;FLjava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$breakWithoutDrop(Level level, BlockPos position, float progress,
                                                        Consumer<ItemStack> drop, CallbackInfo ci) {
        if (!CarpetSettings.createDeployerKeepsGantryScaffolding.value() || level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(position);
        if (GantryBlocks.isProtected(state)) {
            level.destroyBlock(position, false);
            ci.cancel();
        }
    }
}
