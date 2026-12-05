package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateContraptionOverflow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour", remap = false)
abstract class CreateContraptionOverflowMixin {
    @Inject(method = "tickBreaker", require = 0, cancellable = true,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/base/BlockBreakingMovementBehaviour;shouldDestroyStartBlock(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private void neoforgeCarpet$waitForMountedStorage(@Coerce Object context, CallbackInfo ci) {
        if (CreateContraptionOverflow.pauseBeforeBreaking(this, context)) {
            ci.cancel();
        }
    }
}
