package neoforge_carpet.player;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

final class BotRestock {
    private BotRestock() {
    }

    static void replenish(CarpetPlayer bot, InteractionHand hand, ItemStack template, int limit) {
        Inventory inventory = bot.getInventory();
        ItemStack held = bot.getItemInHand(hand);
        ItemStack supply = takeLoose(inventory, held, template, limit);
        if (supply.isEmpty() && CarpetSettings.fakePlayerAutoReplenishmentFromShulkerBox.value()) {
            supply = takeFromShulker(inventory, held, template, Math.min(limit, template.getMaxStackSize()));
        }
        if (supply.isEmpty()) {
            return;
        }
        if (held.isEmpty()) {
            bot.setItemInHand(hand, supply);
        } else {
            held.grow(supply.getCount());
        }
        inventory.setChanged();
    }

    static void replaceWornTools(CarpetPlayer bot) {
        if (!CarpetSettings.fakePlayerAutoReplaceTool.value() || bot.isUsingItem()) {
            return;
        }
        Inventory inventory = bot.getInventory();
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack worn = bot.getItemInHand(hand);
            if (!worn.isDamageableItem() || worn.getMaxDamage() - worn.getDamageValue() > 10) {
                continue;
            }
            for (int slot = 0; slot < inventory.items.size(); slot++) {
                ItemStack spare = inventory.items.get(slot);
                if (slot != inventory.selected && spare.is(worn.getItem()) && spare.isDamageableItem()
                        && spare.getMaxDamage() - spare.getDamageValue() > 10) {
                    inventory.setItem(slot, worn);
                    bot.setItemInHand(hand, spare);
                    inventory.setChanged();
                    break;
                }
            }
        }
    }

    private static ItemStack takeLoose(Inventory inventory, ItemStack held, ItemStack template, int limit) {
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (stack != held && ItemStack.isSameItemSameComponents(template, stack)) {
                return inventory.removeItem(slot, limit);
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack takeFromShulker(Inventory inventory, ItemStack held, ItemStack template, int limit) {
        for (ItemStack box : inventory.items) {
            if (box == held || box.getCount() != 1 || !(box.getItem() instanceof BlockItem item)
                    || !(item.getBlock() instanceof ShulkerBoxBlock)) {
                continue;
            }
            ItemContainerContents contents = box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            for (int slot = 0; slot < contents.getSlots(); slot++) {
                if (!ItemStack.isSameItemSameComponents(template, contents.getStackInSlot(slot))) {
                    continue;
                }
                NonNullList<ItemStack> items = NonNullList.withSize(contents.getSlots(), ItemStack.EMPTY);
                contents.copyInto(items);
                ItemStack supplied = items.get(slot).split(limit);
                box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
                return supplied;
            }
        }
        return ItemStack.EMPTY;
    }
}
