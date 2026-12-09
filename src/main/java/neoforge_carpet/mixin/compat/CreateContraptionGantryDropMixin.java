package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Breaks protected gantry parts without producing drops when a contraption breaks them.
 * The block is still removed normally; only the item drop is suppressed.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour", remap = false)
abstract class CreateContraptionGantryDropMixin {
    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$breakWithoutDrop(MovementContext context, BlockPos position, CallbackInfo ci) {
        if (!CarpetSettings.createDeployerKeepsGantryScaffolding.value()
                || context.world.isClientSide) {
            return;
        }
        BlockState state = context.world.getBlockState(position);
        if (neoforge_carpet.compat.GantryBlocks.isProtected(state)) {
            context.world.destroyBlock(position, false);
            ci.cancel();
        }
    }
}
