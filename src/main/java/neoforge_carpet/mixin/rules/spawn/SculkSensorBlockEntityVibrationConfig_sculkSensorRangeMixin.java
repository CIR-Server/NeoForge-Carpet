// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * sculkSensorRange: overrides the vanilla 8-block sculk sensor listener radius.
 *
 * <p>{@code SculkSensorBlockEntity.VibrationUser} is declared {@code protected} in the
 * {@code InnerClasses} attribute of this Minecraft build, so it cannot be named from a mixin
 * package; the class is addressed by binary name instead. Vanilla
 * {@code VibrationUser#getListenerRadius} just returns the {@code LISTENER_RANGE} constant, which is
 * what the setting defaults to (8), so returning the setting value unconditionally keeps the
 * default-rule behaviour identical and still lets the rule be toggled live.</p>
 */
@Mixin(targets = "net.minecraft.world.level.block.entity.SculkSensorBlockEntity$VibrationUser")
public class SculkSensorBlockEntityVibrationConfig_sculkSensorRangeMixin {
    @Inject(method = "getListenerRadius", at = @At("HEAD"), cancellable = true)
    private void carpet$sculkSensorRange(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(CarpetSettings.sculkSensorRange.value());
    }
}
