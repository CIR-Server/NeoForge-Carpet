package neoforge_carpet.mixin.rules;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.fml.util.thread.EffectiveSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends only the vanilla MAX_HEALTH attribute cap. The server uses its rule,
 * the client uses the snapshot sent by ClientRuleSync. The cap is 65536 while
 * enabled; otherwise the vanilla 1024 cap is left untouched.
 */
@Mixin(RangedAttribute.class)
abstract class RangedAttribute_maxHealthMixin {
    @Inject(method = "sanitizeValue", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$extendMaxHealth(double value, CallbackInfoReturnable<Double> cir) {
        if ((Object) this != Attributes.MAX_HEALTH) {
            return;
        }
        boolean enabled;
        if (EffectiveSide.get().isClient()) {
            // Before the first snapshot arrives, allowing the wider range is harmless:
            // a server with the rule off never sends values above 1024.
            enabled = ClientRuleCache.text("allowExtendedMaxHealth", null) == null
                    || ClientRuleCache.bool("allowExtendedMaxHealth", false);
        } else {
            enabled = CarpetSettings.allowExtendedMaxHealth.value();
        }
        if (enabled) {
            RangedAttribute attribute = (RangedAttribute) (Object) this;
            cir.setReturnValue(Mth.clamp(value, attribute.getMinValue(), 65536.0));
        }
    }
}
