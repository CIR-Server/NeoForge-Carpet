package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cancels Apotheosis' natural/chunk invader spawn attempt. */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.mobs.ApothMobEvents", remap = false)
abstract class ApothInvaderSpawnDisabledMixin {
    @Inject(method = "trySpawnInvader", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$disableInvader(CallbackInfoReturnable<Boolean> cir) {
        if (CarpetSettings.apotheosisInvaderSpawnDisabled.value()) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
