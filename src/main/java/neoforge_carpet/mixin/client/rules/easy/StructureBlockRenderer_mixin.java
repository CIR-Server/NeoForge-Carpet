// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Client-only: lives in the client mixin list (mixin/client/rules/easy), not the common list.
package neoforge_carpet.mixin.client.rules.easy;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.client.renderer.blockentity.StructureBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureBlockRenderer.class)
abstract class StructureBlockRenderer_mixin {
    @Inject(method = "getViewDistance", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$outlineDistance(CallbackInfoReturnable<Integer> cir) {
        int distance = ClientRuleCache.integer("structureBlockOutlineDistance",
                CarpetSettings.structureBlockOutlineDistance.value());
        if (distance != 96) {
            cir.setReturnValue(distance);
        }
    }
}
