package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.compat.CirRecoveryBin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.home.HomeEvents", remap = false)
abstract class CirTrashBinSyncMixin {
    @WrapOperation(method = "lambda$onRegisterCommands$16", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/cirserver/createciraddition/cleanup/TrashBin;getTotalItems()I"))
    private static int neoforgeCarpet$limitOpeningSnapshot(@Coerce Object bin, Operation<Integer> original) {
        int count = original.call(bin);
        // The native server menu synchronizes each selected page through its container slots.
        return bin instanceof CirRecoveryBin recovery && recovery.neoforgeCarpet$hasRecoveryBatches()
                ? Math.min(45, count) : count;
    }
}
