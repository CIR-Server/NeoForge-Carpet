package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerMenu.class)
abstract class MenuQuickCraftStackSizeMixin {
    @Shadow
    public abstract ItemStack getCarried();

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
