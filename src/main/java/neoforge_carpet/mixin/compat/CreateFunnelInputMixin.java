package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import neoforge_carpet.compat.CreateInputSlots;
import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.funnel.FunnelBlockEntity", remap = false)
abstract class CreateFunnelInputMixin {
    @Unique private CreateInputSlots.Watch carpet$watch;

    @WrapOperation(method = {"activateExtractingBeltFunnel", "activateExtractor"}, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/VersionedInventoryTrackerBehaviour;stillWaiting(Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/InvManipulationBehaviour;)Z"))
    private boolean carpet$awaitContents(VersionedInventoryTrackerBehaviour tracker, InvManipulationBehaviour input,
                                          Operation<Boolean> original) {
        if (CarpetSettings.createBetterFunnel.value() && input.getInventory() instanceof CreateInputSlots.Source) {
            if (carpet$watch == null) carpet$watch = new CreateInputSlots.Watch();
            if (carpet$watch.waiting((FunnelBlockEntity) (Object) this, input.getInventory(), tracker)) return true;
        }
        return original.call(tracker, input);
    }
}
