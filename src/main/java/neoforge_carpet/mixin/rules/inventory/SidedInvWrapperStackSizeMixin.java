package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SidedInvWrapper.class, remap = false)
abstract class SidedInvWrapperStackSizeMixin {
    @Shadow
    @Final
    protected WorldlyContainer inv;

    @WrapOperation(method = {"insertItem", "lambda$new$2", "lambda$new$3"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$physicalInsertLimit(ItemStack stack, Operation<Integer> original) {
        int ordinary = original.call(stack);
        return ContainerStackLimits.forContainer(inv, stack, ordinary);
    }
}
