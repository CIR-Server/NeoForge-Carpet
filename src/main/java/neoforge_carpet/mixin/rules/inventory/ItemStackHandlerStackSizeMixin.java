package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemStackHandler.class, remap = false)
abstract class ItemStackHandlerStackSizeMixin {
    @Shadow
    public abstract int getSlotLimit(int slot);

    @ModifyExpressionValue(method = "getStackLimit",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$physicalInsertLimit(int original, int slot, ItemStack stack) {
        return ContainerStackLimits.forHandler((ItemStackHandler) (Object) this, stack, original);
    }

    @ModifyExpressionValue(method = "extractItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$physicalExtractLimit(int original, int slot, @Local ItemStack stack) {
        int limit = ContainerStackLimits.forHandler((ItemStackHandler) (Object) this, stack, original);
        return limit == original ? original : Math.min(limit, getSlotLimit(slot));
    }
}
