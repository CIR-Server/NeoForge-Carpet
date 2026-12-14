package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.signal.SignalBlock;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import neoforge_carpet.compat.StructureLimits;
import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.entity.Navigation", remap = false)
abstract class CreateIntersectionMixin {
    @Shadow public Train train;

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void carpet$holdAtBlockedJunction(CallbackInfo ci) {
        if (!CarpetSettings.createTrainIntersectionProtection.value() || train.manualTick
                || train.graph == null || train.runtime.paused || train.navigation.destination == null) return;
        // Create has already walked the chosen path, tested occupancy and made any reservations.
        var signal = train.navigation.waitingForSignal;
        double remaining = train.navigation.distanceToSignal;
        if (signal == null || signal.getFirst() == null || !Double.isFinite(remaining) || remaining < 0
                || remaining > Math.abs(train.speed) + 0.5) return;
        SignalBoundary boundary = train.graph.getPoint(EdgePointType.SIGNAL, signal.getFirst());
        if (boundary == null || boundary.types.get(signal.getSecond()) != SignalBlock.SignalType.CROSS_SIGNAL) return;
        // Native waiting time advances only within 1/16 block or at a station. Keep rerouting alive
        // while held at our larger clearance, without double-counting either native case.
        if (remaining > 0.0625 && remaining <= 0.5 && train.getCurrentStation() == null) {
            train.navigation.ticksWaitingForSignal++;
        }
        train.speed = StructureLimits.approach(train.speed, remaining);
        train.targetSpeed = StructureLimits.approach(train.targetSpeed, remaining);
    }
}
