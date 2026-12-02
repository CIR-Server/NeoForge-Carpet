package neoforge_carpet.player;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

/** Gives the wearer's native slot its own menu index and display position. */
final class BotEquipmentSlot extends Slot {
    private final Slot equipment;
    private final BooleanSupplier available;

    BotEquipmentSlot(Slot equipment, int x, int y, BooleanSupplier available) {
        super(equipment.container, equipment.getContainerSlot(), x, y);
        this.equipment = equipment;
        this.available = available;
    }

    @Override
    public boolean isActive() {
        return available.getAsBoolean() && equipment.isActive();
    }

    @Override
    public ItemStack getItem() {
        return isActive() ? equipment.getItem() : ItemStack.EMPTY;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return isActive() && equipment.mayPlace(stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return isActive() && equipment.mayPickup(player);
    }

    @Override
    public boolean allowModification(Player player) {
        return isActive() && equipment.allowModification(player);
    }

    @Override
    public void set(ItemStack stack) {
        equipment.set(stack);
    }

    @Override
    public void setByPlayer(ItemStack stack, ItemStack previous) {
        equipment.setByPlayer(stack, previous);
    }

    @Override
    public ItemStack remove(int amount) {
        return equipment.remove(amount);
    }

    @Override
    public void onTake(Player player, ItemStack stack) {
        equipment.onTake(player, stack);
    }

    @Override
    public void setChanged() {
        equipment.setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return equipment.getMaxStackSize();
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return equipment.getMaxStackSize(stack);
    }

    @Override
    public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
        return equipment.getNoItemIcon();
    }
}
