package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import neoforge_carpet.compat.CreateInputSlots;
import neoforge_carpet.settings.CarpetSettings;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour", remap = false)
abstract class CreateFunnelWindowMixin {
    // Narrow only the local extraction view, before CIR Addition's optional prefix hint.
    // The real capability remains in place for filters, version tracking and insertion.
    @ModifyExpressionValue(method = "extract(Lcom/simibubi/create/foundation/item/ItemHelper$ExtractionCountMode;ILjava/util/function/Predicate;)Lnet/minecraft/world/item/ItemStack;",
            require = 0, at = @At(value = "FIELD",
            target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/InvManipulationBehaviour;targetCapability:Ljava/lang/Object;"))
    private Object carpet$limitScan(Object original) {
        if (!CarpetSettings.createBetterFunnel.value() || !(original instanceof IItemHandler inventory)) return original;
        return CreateInputSlots.window(((InvManipulationBehaviour) (Object) this).blockEntity, inventory);
    }
}
