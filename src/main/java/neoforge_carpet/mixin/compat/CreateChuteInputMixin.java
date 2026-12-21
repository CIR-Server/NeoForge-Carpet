package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import neoforge_carpet.compat.CreateInputSlots;
import neoforge_carpet.settings.CarpetSettings;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.chute.ChuteBlockEntity", remap = false)
abstract class CreateChuteInputMixin {
    @Unique private CreateInputSlots.Watch carpet$watch;

    @WrapOperation(method = "handleInput", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/VersionedInventoryTrackerBehaviour;stillWaiting(Lnet/neoforged/neoforge/items/IItemHandler;)Z"))
    private boolean carpet$awaitContents(VersionedInventoryTrackerBehaviour tracker, IItemHandler input,
                                          Operation<Boolean> original) {
        if (CarpetSettings.createBetterChute.value() && input instanceof CreateInputSlots.Source) {
            if (carpet$watch == null) carpet$watch = new CreateInputSlots.Watch();
            if (carpet$watch.waiting((ChuteBlockEntity) (Object) this, input, tracker)) return true;
        }
        return original.call(tracker, input);
    }

    @ModifyArg(method = "handleInput", index = 0, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/item/ItemHelper;extract(Lnet/neoforged/neoforge/items/IItemHandler;Ljava/util/function/Predicate;Lcom/simibubi/create/foundation/item/ItemHelper$ExtractionCountMode;IZ)Lnet/minecraft/world/item/ItemStack;"))
    private IItemHandler carpet$limitScan(IItemHandler inventory) {
        if (!CarpetSettings.createBetterChute.value()) return inventory;
        return CreateInputSlots.window((ChuteBlockEntity) (Object) this, inventory);
    }
}
