// Compatibility for AE2 Lightning Tech's Overload TNT (ae2lt).
// Its terrain damage is a custom LightningBlastTask, not a vanilla Explosion, so the generic
// ExplosionEvent.Detonate seam cannot see it. When explosionNoBlockDamage is on we keep the task
// scheduled (lightning still strikes) and the task mixin suppresses only block destruction.
package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.NeoForgeCarpet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.entity.OverloadTntEntity", remap = false)
abstract class Ae2ltOverloadTntMixin {
    @ModifyExpressionValue(method = "explode", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/moakiee/ae2lt/config/AE2LTCommonConfig;overloadTntEnableTerrainDamage()Z"))
    private boolean neoforgeCarpet$keepLightningWhenProtected(boolean original) {
        return original || NeoForgeCarpet.explosionNoBlockDamage();
    }
}
