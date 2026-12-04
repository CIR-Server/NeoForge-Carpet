package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import neoforge_carpet.rules.inventory.VanillaStackSync;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeInventoryShulkerBoxMixin {
    @Shadow
    public ServerPlayer player;

    @ModifyExpressionValue(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ServerboundSetCreativeModeSlotPacket;itemStack()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack neoforgeCarpet$restoreCreativeStack(ItemStack stack) {
        return VanillaStackSync.restore(stack);
    }

    @ModifyArg(method = "handleContainerClick", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;setRemoteSlotNoCopy(ILnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack neoforgeCarpet$restoreSlotPrediction(ItemStack stack) {
        return VanillaStackSync.restore(stack);
    }

    @ModifyArg(method = "handleContainerClick", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;setRemoteCarried(Lnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack neoforgeCarpet$restoreCursorPrediction(ItemStack stack) {
        return VanillaStackSync.restore(stack);
    }

    @WrapOperation(method = "handleSetCreativeModeSlot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$validateCreativeStackCount(ItemStack stack, Operation<Integer> original,
                                                         ServerboundSetCreativeModeSlotPacket packet) {
        int ordinary = original.call(stack);
        int slot = packet.slotNum();
        if (slot >= 0 && (slot < InventoryMenu.INV_SLOT_START || slot > InventoryMenu.SHIELD_SLOT)) {
            return ordinary;
        }
        int limit = ContainerStackLimits.forContainer(player.getInventory(), stack, ordinary);
        return limit == ordinary || slot < 0 ? limit : Math.min(limit, player.inventoryMenu.getSlot(slot).getMaxStackSize(stack));
    }
}
