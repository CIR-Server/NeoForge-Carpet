package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = InvWrapper.class, remap = false)
abstract class InvWrapperStackSizeMixin {
    @WrapOperation(method = "insertItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$physicalInsertLimit(ItemStack stack, Operation<Integer> original) {
        return ContainerStackLimits.forHandler((InvWrapper) (Object) this, stack, original.call(stack));
    }
}
