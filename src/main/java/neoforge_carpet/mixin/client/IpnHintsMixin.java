package neoforge_carpet.mixin.client;

import neoforge_carpet.client.BotInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.anti_ad.mc.ipnext.integration.HintsManagerNG", remap = false)
abstract class IpnHintsMixin {
    @Inject(method = "getIgnoredClass", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$ignoreProtectedPages(Class<?> screen, CallbackInfoReturnable<Class<?>> result) {
        if (screen == BotInventoryScreen.Protected.class) {
            result.setReturnValue(screen);
        }
    }
}
