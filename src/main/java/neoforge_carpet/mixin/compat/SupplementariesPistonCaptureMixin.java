package neoforge_carpet.mixin.compat;

import neoforge_carpet.rules.piston.PistonBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
        "net.mehvahdjukaar.supplementaries.common.misc.block_movement.BlockMovementHelper",
        "net.mehvahdjukaar.supplementaries.common.misc.block_movement.PistonMovementHelper"
}, remap = false)
abstract class SupplementariesPistonCaptureMixin {
    @Inject(method = "captureAndDetachBlockEntity", at = @At("HEAD"), cancellable = true)
    private static void carpet$skipDuplicateCapture(Level level, BlockPos source, CallbackInfoReturnable<CompoundTag> cir) {
        // A second lookup can create an empty block entity at the old position and overwrite the carried inventory.
        if (PistonBlockEntities.alreadyCaptured(level, source)) {
            cir.setReturnValue(null);
        }
    }
}
