package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.tank.BoilerData", remap = false)
abstract class CreateBoilerDataMixin {
    @Unique private float carpet$lastSupply = Float.NaN;

    @Inject(method = {"read", "clear"}, at = @At("HEAD"), require = 0)
    private void carpet$invalidateSample(CallbackInfo ci) {
        carpet$lastSupply = Float.NaN;
    }

    // Heat and topology changes have their own notifyUpdate calls. Only deduplicate
    // the unconditional notification after Create's five-tick rolling water sample.
    @WrapWithCondition(method = "tick", require = 0, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;notifyUpdate()V"))
    private boolean carpet$waterChanged(FluidTankBlockEntity controller) {
        if (controller.getClass() != FluidTankBlockEntity.class || controller.boiler.attachedEngines == 0
                || !CarpetSettings.createBetterBoiler.value()) {
            carpet$lastSupply = Float.NaN;
            return true;
        }
        float supply = controller.boiler.waterSupply;
        if (supply == carpet$lastSupply) return false;
        carpet$lastSupply = supply;
        return true;
    }
}
