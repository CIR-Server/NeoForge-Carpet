package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import neoforge_carpet.compat.BoilerEngineState;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity", remap = false)
abstract class CreateSteamEngineMixin {
    @Shadow protected ScrollOptionBehaviour<?> movementDirection;
    @Unique private BoilerEngineState carpet$output;

    // After SmartBlockEntity.tick so behaviour, initialization and lazy ticks still run.
    @Inject(method = "tick", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/steamEngine/SteamEngineBlockEntity;getTank()Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;"))
    private void carpet$skipStableOutput(CallbackInfo ci) {
        var engine = (SteamEngineBlockEntity) (Object) this;
        if (engine.getClass() != SteamEngineBlockEntity.class || !(engine.getLevel() instanceof ServerLevel)
                || engine.isVirtual() || !CarpetSettings.createBetterBoiler.value()) {
            carpet$output = null;
            return;
        }
        if (carpet$output == null) carpet$output = new BoilerEngineState();
        else if (carpet$output.unchanged(engine, movementDirection.getValue())) ci.cancel();
        else carpet$output.invalidate();
    }

    @Inject(method = "tick", require = 0, at = @At(value = "INVOKE", ordinal = 1, shift = At.Shift.AFTER,
            target = "Lcom/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity;update(Lnet/minecraft/core/BlockPos;IF)V"))
    private void carpet$rememberOutput(CallbackInfo ci, @Local FluidTankBlockEntity tank,
                                      @Local PoweredShaftBlockEntity shaft) {
        if (carpet$output != null) {
            carpet$output.remember((SteamEngineBlockEntity) (Object) this, tank, shaft, movementDirection.getValue());
        }
    }
}
