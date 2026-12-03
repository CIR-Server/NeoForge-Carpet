package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(AbstractContainerMenu.class)
abstract class MenuQuickCraftStackSizeMixin {
    @Shadow
    public abstract ItemStack getCarried();

    @ModifyExpressionValue(method = "moveItemStackTo",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isStackable()Z"))
    private boolean neoforgeCarpet$canMergeShulkerBoxes(boolean original, ItemStack stack) {
        return original || ContainerStackLimits.forShulkerBoxes(this, stack, 1) > 1;
    }

    @WrapOperation(method = "doClick", slice = @Slice(from = @At(value = "FIELD",
            target = "Lnet/minecraft/world/inventory/ClickType;PICKUP_ALL:Lnet/minecraft/world/inventory/ClickType;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$pickAllShulkerBoxLimit(ItemStack stack, Operation<Integer> original) {
        return ContainerStackLimits.forShulkerBoxes(this, stack, original.call(stack));
    }

    @ModifyExpressionValue(method = "doClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I", ordinal = 1))
    private int neoforgeCarpet$takeStackOntoCursor(int original, @Local Slot slot) {
        return ContainerStackLimits.forSlot(slot, getCarried(), original);
    }

    @ModifyExpressionValue(method = "canItemQuickReplace",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private static int neoforgeCarpet$quickReplaceLimit(int original, Slot slot, ItemStack stack) {
        return ContainerStackLimits.forQuickCraft(slot, stack, original);
    }

    @ModifyExpressionValue(method = "doClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I", ordinal = 0))
    private int neoforgeCarpet$quickCraftLimit(int original, @Local Slot slot) {
        return ContainerStackLimits.forQuickCraft(slot, getCarried(), original);
    }
}
