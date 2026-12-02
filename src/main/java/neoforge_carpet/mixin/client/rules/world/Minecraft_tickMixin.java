// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.client.rules.world;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class Minecraft_tickMixin
{
    @Inject(method = "getTickTargetMillis", at = @At("HEAD"), cancellable = true)
    private void onGetTickTargetMillis(float partialTicks, CallbackInfoReturnable<Float> cir)
    {
        if (!ClientRuleCache.bool("smoothClientAnimations", CarpetSettings.smoothClientAnimations.value()))
        {
            cir.setReturnValue(partialTicks);
        }
    }
}
