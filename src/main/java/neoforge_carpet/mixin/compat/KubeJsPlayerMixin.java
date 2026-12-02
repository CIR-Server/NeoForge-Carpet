package neoforge_carpet.mixin.compat;

import neoforge_carpet.player.CarpetPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.latvian.mods.kubejs.core.PlayerKJS", remap = false)
interface KubeJsPlayerMixin {
    @Inject(method = "kjs$isFake", at = @At("HEAD"), cancellable = true, require = 1)
    private void neoforgeCarpet$recognizeCarpetPlayer(CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof CarpetPlayer) {
            result.setReturnValue(true);
        }
    }
}
