package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HopperBlockEntity.class)
abstract class HopperShulkerBoxMixin {
    @WrapOperation(method = "isFullContainer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private static int neoforgeCarpet$checkShulkerCapacity(ItemStack stack, Operation<Integer> original,
            Container destination) {
        return neoforgeCarpet$slotLimit(destination, stack, original.call(stack));
    }

    @WrapOperation(method = "tryMoveInItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private static int neoforgeCarpet$insertShulkerCapacity(ItemStack stack, Operation<Integer> original,
            Container source, Container destination) {
        return neoforgeCarpet$slotLimit(destination, stack, original.call(stack));
    }

    @WrapOperation(method = "tryMoveInItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;canMergeItems(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean neoforgeCarpet$canMergeShulkerBoxes(ItemStack existing, ItemStack incoming,
            Operation<Boolean> original, Container source, Container destination) {
        if (original.call(existing, incoming)) {
            return true;
        }
        int ordinary = existing.getMaxStackSize();
        int limit = neoforgeCarpet$slotLimit(destination, existing, ordinary);
        return limit > ordinary && existing.getCount() < limit
                && ItemStack.isSameItemSameComponents(existing, incoming);
    }

    @Unique
    private static int neoforgeCarpet$slotLimit(Container destination, ItemStack stack, int ordinary) {
        int limit = ContainerStackLimits.forShulkerBoxes(destination, stack, ordinary);
        return limit > ordinary ? Math.min(limit, destination.getMaxStackSize()) : ordinary;
    }
}
