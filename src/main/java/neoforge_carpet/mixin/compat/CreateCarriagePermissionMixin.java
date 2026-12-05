package neoforge_carpet.mixin.compat;

import java.util.Collection;
import neoforge_carpet.compat.CreateTrainPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.entity.CarriageContraptionEntity", remap = false)
abstract class CreateCarriagePermissionMixin {
    @Inject(method = "startControlling", at = @At("HEAD"), require = 0, cancellable = true)
    private void neoforgeCarpet$allowManualDriver(BlockPos controls, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!CreateTrainPermissions.allowsControl(player, this, true)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "control", at = @At("HEAD"), require = 0, cancellable = true)
    private void neoforgeCarpet$checkManualInput(BlockPos controls, Collection<Integer> keys,
                                               Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!CreateTrainPermissions.allowsControl(player, this, false)) {
            cir.setReturnValue(false);
        }
    }
}
