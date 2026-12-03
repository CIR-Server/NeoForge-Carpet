package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.depot.DepotBehaviour", remap = false)
abstract class CreateDepotStackLimitMixin {
    @WrapOperation(method = {"insert", "getRemainingSpace", "lambda$new$0"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$physicalDepotStackLimit(ItemStack stack, Operation<Integer> original) {
        int limit = original.call(stack);
        var storage = ((BlockEntityBehaviour) (Object) this).blockEntity;
        // The weighted ejector also uses DepotBehaviour and owns its own item limit.
        return storage instanceof DepotBlockEntity ? ContainerStackLimits.forPhysicalStorage(storage, stack, limit) : limit;
    }
}
