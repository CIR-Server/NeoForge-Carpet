package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HopperBlockEntity.class)
abstract class HopperShulkerBoxMixin {
    @WrapOperation(method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;tryMoveInItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack neoforgeCarpet$keepExcessBoxes(Container source, Container destination, ItemStack stack,
            int slot, Direction direction, Operation<ItemStack> original) {
        if (stack.getCount() <= 1 || !ContainerStackLimits.isEmptyVanillaShulkerBox(stack)
                || !destination.getItem(slot).isEmpty()) {
            return original.call(source, destination, stack, slot, direction);
        }

        // The empty-slot branch treats the offered stack as fully inserted even if setItem clamps it.
        int capacity = destination.getMaxStackSize(stack);
        if (capacity <= 0) {
            return stack;
        }
        if (stack.getCount() <= capacity) {
            return original.call(source, destination, stack, slot, direction);
        }
        ItemStack remainder = original.call(source, destination, stack.copyWithCount(capacity), slot, direction);
        return stack.copyWithCount(stack.getCount() - capacity + remainder.getCount());
    }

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
