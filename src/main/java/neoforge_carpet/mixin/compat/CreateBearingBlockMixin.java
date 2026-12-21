package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.compat.BearingOptimizer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour", remap = false)
abstract class CreateBearingBlockMixin {
    @Inject(method = "destroyBlock", at = @At("HEAD"), require = 1)
    private void carpet$sourceBlock(MovementContext context, BlockPos pos, CallbackInfo ci) {
        // The source block and the stored drop may differ, e.g. stone and cobblestone.
        if (neoforge_carpet.settings.CarpetSettings.createBearingCollisionOptimization.value()) {
            BearingOptimizer.product(context, context.world.getBlockState(pos).getBlock());
        }
    }
}
