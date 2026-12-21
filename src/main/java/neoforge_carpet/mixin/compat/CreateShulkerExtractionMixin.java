package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.compat.CreateInputSlots;
import neoforge_carpet.mixin.rules.inventory.CombinedInventoryAccess;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.item.ItemHelper", remap = false)
abstract class CreateShulkerExtractionMixin {
    @Unique
    private static final String EXTRACTION =
            "extract(Lnet/neoforged/neoforge/items/IItemHandler;Ljava/util/function/Predicate;Lcom/simibubi/create/foundation/item/ItemHelper$ExtractionCountMode;IZ)Lnet/minecraft/world/item/ItemStack;";

    @WrapOperation(method = EXTRACTION, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private static int neoforgeCarpet$perSlotExtractionLimit(ItemStack stack, Operation<Integer> original,
                                                            IItemHandler inventory) {
        return neoforgeCarpet$extractionLimit(inventory, stack, original.call(stack));
    }

    @WrapOperation(method = EXTRACTION, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/item/ItemHelper;canItemStackAmountsStack(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean neoforgeCarpet$collectAcrossSlots(ItemStack next, ItemStack collected,
                                                            Operation<Boolean> original, IItemHandler inventory) {
        return original.call(next, collected) || ItemStack.isSameItemSameComponents(next, collected)
                && next.getCount() + collected.getCount() <= neoforgeCarpet$extractionLimit(inventory, next, next.getMaxStackSize());
    }

    @Unique
    private static int neoforgeCarpet$extractionLimit(IItemHandler inventory, ItemStack stack, int original) {
        if (original >= 64) return original;
        inventory = CreateInputSlots.physical(inventory);
        if (inventory instanceof CreateVersionedInventoryAccess wrapper) {
            inventory = wrapper.neoforgeCarpet$wrappedInventory();
        }
        if (inventory instanceof CombinedInventoryAccess wrapper) {
            int limit = ContainerStackLimits.forPhysicalStorage(inventory, stack, original);
            if (limit > original) {
                for (IItemHandler part : wrapper.neoforgeCarpet$inventories()) {
                    limit = Math.min(limit, ContainerStackLimits.forHandler(part, stack, original));
                }
            }
            return limit;
        }
        return ContainerStackLimits.forHandler(inventory, stack, original);
    }
}
