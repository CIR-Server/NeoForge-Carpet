package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SlotItemHandler.class, remap = false)
abstract class SlotItemHandlerStackSizeMixin {
    @ModifyExpressionValue(method = "getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$physicalSlotLimit(int original, ItemStack stack) {
        return ContainerStackLimits.forSlot((Slot) (Object) this, stack, original);
    }
}
