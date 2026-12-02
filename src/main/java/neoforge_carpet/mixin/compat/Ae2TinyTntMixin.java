package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.NeoForgeCarpet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "appeng.entity.TinyTNTPrimedEntity", remap = false)
abstract class Ae2TinyTntMixin {
    // AE2 posts Detonate before it computes its own block damage.
    @ModifyExpressionValue(method = "explode", at = @At(value = "INVOKE",
            target = "Lappeng/core/AEConfig;isTinyTntBlockDamageEnabled()Z"), require = 0)
    private boolean neoforgeCarpet$allowBlockDamage(boolean allowed) {
        return allowed && !NeoForgeCarpet.explosionNoBlockDamage();
    }
}
