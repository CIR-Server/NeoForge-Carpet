package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import neoforge_carpet.metrics.lifetime.CreateStructureTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.GlobalRailwayManager", remap = false)
abstract class CreateRailwayLifetimeMixin {
    @WrapOperation(method = "addTrain", require = 0,
            at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object neoforgeCarpet$trainAdded(Map<?, ?> trains, Object id, Object train, Operation<Object> original) {
        Object previous = original.call(trains, id, train);
        if (previous == null) {
            CreateStructureTracker.trainChanged(this, train, true);
        }
        return previous;
    }

    @WrapOperation(method = {"removeTrain", "tickTrains"}, require = 0,
            at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object neoforgeCarpet$trainRemoved(Map<?, ?> trains, Object id, Operation<Object> original) {
        Object train = original.call(trains, id);
        if (train != null) {
            CreateStructureTracker.trainChanged(this, train, false);
        }
        return train;
    }
}
