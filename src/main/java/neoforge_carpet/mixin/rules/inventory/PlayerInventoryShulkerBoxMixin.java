package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import neoforge_carpet.rules.inventory.VanillaStackSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Inventory.class)
abstract class PlayerInventoryShulkerBoxMixin {
    @ModifyExpressionValue(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$spaceForReturningStack(int original, ItemStack stack) {
        return ContainerStackLimits.forContainer((Inventory) (Object) this, stack, original);
    }

    @ModifyArg(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", index = 3,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/game/ClientboundContainerSetSlotPacket;<init>(IIILnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack neoforgeCarpet$syncReturnedStack(ItemStack stack) {
        return ((Inventory) (Object) this).player instanceof ServerPlayer player
                ? VanillaStackSync.inventoryPreview(player, stack) : stack;
    }

    @ModifyExpressionValue(method = "hasRemainingSpaceForItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isStackable()Z"))
    private boolean neoforgeCarpet$canMergeShulkerBoxes(boolean original, ItemStack existing) {
        return original || ContainerStackLimits.forShulkerBoxes(this, existing, 1) > 1;
    }
}
