package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotItemHandler;
import neoforge_carpet.compat.CreateInputSlots;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint", remap = false)
abstract class CreateArmDepotMixin {
    @WrapOperation(method = "getSlotCount", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/items/IItemHandler;getSlots()I"))
    private int carpet$checkDepot(IItemHandler handler, Operation<Integer> original, ArmBlockEntity arm) {
        if (handler.getClass() == DepotItemHandler.class && handler instanceof CreateInputSlots.Depot depot
                && ((Object) this).getClass() == AllArmInteractionPointTypes.DepotPoint.class
                && CarpetSettings.createBetterMechanicalArm.value()
                && arm.getLevel() instanceof ServerLevel && !arm.isVirtual()) return depot.carpet$activeSlots();
        return original.call(handler);
    }
}
