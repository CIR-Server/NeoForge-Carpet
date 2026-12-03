package neoforge_carpet.client;

import neoforge_carpet.player.CuriosEquipment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

import static neoforge_carpet.player.BotInventoryPage.*;
import static net.minecraft.world.inventory.InventoryMenu.*;

/** Uses vanilla chest packets for the equipment view and leaves gear validation to the wearer on the server. */
public final class BotEquipmentMenuView extends ChestMenu {
    private static final List<ResourceLocation> ARMOR_ICONS = List.of(EMPTY_ARMOR_SLOT_HELMET,
            EMPTY_ARMOR_SLOT_CHESTPLATE, EMPTY_ARMOR_SLOT_LEGGINGS, EMPTY_ARMOR_SLOT_BOOTS, EMPTY_ARMOR_SLOT_SHIELD);

    public BotEquipmentMenuView(int id, Inventory inventory, List<String> curios) {
        this(id, inventory, new SimpleContainer(EQUIPMENT.storageSlots()), curios);
    }

    private BotEquipmentMenuView(int id, Inventory inventory, SimpleContainer contents, List<String> curios) {
        super(EQUIPMENT.menuType(), id, inventory, contents, EQUIPMENT.rows());
        for (int index = 0; index < EQUIPMENT.storageSlots(); index++) {
            Slot slot;
            int curio = curioIndex(index);
            if (index < ARMOR_AND_OFFHAND_SLOTS) {
                slot = visibleSlot(contents, index, armorX(index), armorY(index), ARMOR_ICONS.get(index));
            } else if (curio >= 0 && curio < curios.size()) {
                slot = visibleSlot(contents, index, curioX(curio), curioY(curio), CuriosEquipment.slotIcon(curios.get(curio)));
            } else {
                slot = new Slot(contents, index, 0, 0) {
                    @Override
                    public boolean isActive() {
                        return false;
                    }
                };
            }
            // Keep the chest's original slot count, order, and synchronization buffers.
            slot.index = index;
            slots.set(index, slot);
        }
        int trim = (EQUIPMENT.rows() - BAG.rows()) * 18;
        for (int index = EQUIPMENT.storageSlots(); index < slots.size(); index++) {
            Slot original = getSlot(index);
            Slot compact = new Slot(inventory, original.getContainerSlot(), original.x, original.y - trim);
            compact.index = index;
            slots.set(index, compact);
        }
    }

    private static Slot visibleSlot(SimpleContainer contents, int index, int x, int y, ResourceLocation icon) {
        Slot slot = new Slot(contents, index, x, y) {
            @Override
            public int getMaxStackSize() {
                return index < ARMOR_AND_OFFHAND_SLOTS - 1 ? 1 : super.getMaxStackSize();
            }
        };
        return icon == null ? slot : slot.setBackground(BLOCK_ATLAS, icon);
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        // The viewing player's attributes and Curios rules can differ from the bot's.
        if (slot < 0 || slot >= EQUIPMENT.storageSlots()) {
            super.clicked(slot, button, type, player);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index >= EQUIPMENT.storageSlots();
    }
}
