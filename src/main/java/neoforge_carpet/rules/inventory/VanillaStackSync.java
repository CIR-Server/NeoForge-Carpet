package neoforge_carpet.rules.inventory;

import neoforge_carpet.network.ClientRulesPayload;
import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class VanillaStackSync implements ContainerSynchronizer {
    private static final String PREVIEW = "neoforge_carpet:container_stack_preview";

    private final ContainerSynchronizer delegate;

    private VanillaStackSync(ContainerSynchronizer delegate) {
        this.delegate = delegate;
    }

    public static boolean needsPreview(ServerPlayer player) {
        return player.connection != null && !(player instanceof CarpetPlayer) && !player.isFakePlayer()
                && !player.connection.hasChannel(ClientRulesPayload.TYPE);
    }

    public static ContainerSynchronizer wrap(ServerPlayer player, AbstractContainerMenu menu,
                                             ContainerSynchronizer synchronizer) {
        return needsPreview(player) && !ContainerStackLimits.isAeStorage(menu)
                ? new VanillaStackSync(synchronizer) : synchronizer;
    }

    @Override
    public void sendInitialData(AbstractContainerMenu menu, NonNullList<ItemStack> items, ItemStack carried, int[] data) {
        NonNullList<ItemStack> display = items;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            ItemStack preview = slotPreview(menu, i, stack);
            if (preview != stack) {
                if (display == items) {
                    display = NonNullList.of(ItemStack.EMPTY, items.toArray(ItemStack[]::new));
                }
                display.set(i, preview);
            }
        }
        delegate.sendInitialData(menu, display, cursorPreview(menu, carried), data);
    }

    @Override
    public void sendSlotChange(AbstractContainerMenu menu, int index, ItemStack stack) {
        delegate.sendSlotChange(menu, index, slotPreview(menu, index, stack));
    }

    @Override
    public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) {
        delegate.sendCarriedChange(menu, cursorPreview(menu, stack));
    }

    @Override
    public void sendDataChange(AbstractContainerMenu menu, int index, int value) {
        delegate.sendDataChange(menu, index, value);
    }

    public static ItemStack inventoryPreview(ServerPlayer player, ItemStack stack) {
        if (!needsPreview(player) || ContainerStackLimits.isAeStorage(player.containerMenu) || stack.isEmpty()) {
            return stack;
        }
        return preview(stack, ContainerStackLimits.forContainer(player.getInventory(), stack, stack.getMaxStackSize()));
    }

    private static ItemStack slotPreview(AbstractContainerMenu menu, int index, ItemStack stack) {
        if (stack.isEmpty() || index < 0 || index >= menu.slots.size()) {
            return stack;
        }
        Slot slot = menu.getSlot(index);
        return slot instanceof ResultSlot ? stack
                : preview(stack, ContainerStackLimits.forSlot(slot, stack, stack.getMaxStackSize()));
    }

    private static ItemStack cursorPreview(AbstractContainerMenu menu, ItemStack stack) {
        return stack.isEmpty() ? stack
                : preview(stack, ContainerStackLimits.forPhysicalStorage(menu, stack, stack.getMaxStackSize()));
    }

    private static ItemStack preview(ItemStack stack, int limit) {
        if (limit <= stack.getMaxStackSize() || stack.has(DataComponents.MAX_DAMAGE)) {
            return stack;
        }
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null && existing.contains(PREVIEW)) {
            return stack;
        }

        CompoundTag data = existing == null ? new CompoundTag() : existing.copyTag();
        CompoundTag state = new CompoundTag();
        state.putInt("max_stack_size", stack.getOrDefault(DataComponents.MAX_STACK_SIZE, 0));
        state.putInt("display_limit", limit);
        state.putBoolean("had_custom_data", existing != null);
        data.put(PREVIEW, state);

        // The vanilla client needs the limit to predict clicks and report creative slot changes.
        ItemStack copy = stack.copy();
        copy.set(DataComponents.MAX_STACK_SIZE, limit);
        copy.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return copy;
    }

    public static ItemStack restore(ItemStack stack) {
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing == null || !existing.contains(PREVIEW)) {
            return stack;
        }
        CompoundTag data = existing.copyTag();
        if (!data.contains(PREVIEW, Tag.TAG_COMPOUND)) {
            return stack;
        }
        CompoundTag state = data.getCompound(PREVIEW);
        int limit = state.getInt("max_stack_size");
        int shown = state.getInt("display_limit");
        if (!state.contains("max_stack_size", Tag.TAG_INT) || shown < 2 || shown > 64 || limit < 0 || limit >= shown
                || stack.getMaxStackSize() != shown) {
            return stack;
        }

        data.remove(PREVIEW);
        ItemStack copy = stack.copy();
        copy.set(DataComponents.MAX_STACK_SIZE, limit == 0 ? null : limit);
        copy.set(DataComponents.CUSTOM_DATA, data.isEmpty() && !state.getBoolean("had_custom_data")
                ? null : CustomData.of(data));
        return copy;
    }
}
