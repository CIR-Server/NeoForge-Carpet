package neoforge_carpet.mixin.client;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeShulkerDropMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$dropShulkerBoxesFromRealSlot(Slot slot, int slotId, int button, ClickType type,
                                                           CallbackInfo ci) {
        if (type != ClickType.THROW || slot == null || slot.getItem().getCount() <= 1
                || !ContainerStackLimits.isEmptyVanillaShulkerBox(slot.getItem())) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        var player = client.player;
        var connection = client.getConnection();
        if (player == null || connection == null || slot.container != player.getInventory()) {
            return;
        }

        var inventory = player.inventoryMenu;
        for (Slot actual : inventory.slots) {
            if (actual.container == slot.container && actual.getSlotIndex() == slot.getSlotIndex()) {
                // Let the server drop from the real slot and synchronize its remainder in the same action.
                connection.send(new ServerboundContainerClickPacket(inventory.containerId, inventory.getStateId(),
                        actual.index, button, ClickType.THROW, ItemStack.EMPTY, Int2ObjectMaps.emptyMap()));
                ci.cancel();
                return;
            }
        }
    }
}
