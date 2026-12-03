package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Inventory.class)
abstract class PlayerInventoryShulkerBoxMixin {
    @ModifyExpressionValue(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$spaceForReturningStack(int original, ItemStack stack) {
        return ContainerStackLimits.forContainer((Inventory) (Object) this, stack, original);
    }

    @ModifyExpressionValue(method = "hasRemainingSpaceForItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isStackable()Z"))
    private boolean neoforgeCarpet$canMergeShulkerBoxes(boolean original, ItemStack existing) {
        return original || ContainerStackLimits.forShulkerBoxes(this, existing, 1) > 1;
    }
}
