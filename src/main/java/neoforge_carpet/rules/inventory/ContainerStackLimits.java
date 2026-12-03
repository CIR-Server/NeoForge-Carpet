package neoforge_carpet.rules.inventory;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

/** Changes physical slot limits while leaving item components and network storage keys intact. */
public final class ContainerStackLimits {
    private static final int COMPRESSED_LIMIT = 64;
    private static final ClassValue<Boolean> AE_STORAGE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                String name = current.getName();
                if (name.startsWith("appeng.") || name.startsWith("com.moakiee.ae2lt.")
                        || name.startsWith("com.glodblock.github.") || name.startsWith("com.extendedae_plus.")
                        || name.startsWith("cn.dancingsnow.neoecoae.") || name.startsWith("net.pedroksl.advanced_ae.")
                        || name.startsWith("com.wintercogs.ae2omnicells.")) {
                    return true;
                }
            }
            return false;
        }
    };

    private ContainerStackLimits() {
    }

    public static int forContainer(Container container, ItemStack stack, int original) {
        return forPhysicalStorage(container, stack, original);
    }

    public static int forHandler(IItemHandler handler, ItemStack stack, int original) {
        if (handler instanceof InvWrapper wrapped && !isAeStorage(handler)) {
            return forContainer(wrapped.getInv(), stack, original);
        }
        if (handler instanceof ItemStackHandler || handler instanceof SidedInvWrapper) {
            return forPhysicalStorage(handler, stack, original);
        }
        return original;
    }

    public static int forSlot(Slot slot, ItemStack stack, int original) {
        if (original >= COMPRESSED_LIMIT || slot.isFake() || isAeStorage(slot)) {
            return original;
        }
        if (slot instanceof SlotItemHandler handler) {
            return forHandler(handler.getItemHandler(), stack, original);
        }
        return forContainer(slot.container, stack, original);
    }

    public static int forQuickCraft(Slot slot, ItemStack stack, int original) {
        int limit = forSlot(slot, stack, original);
        return limit == original ? original : Math.min(limit, slot.getMaxStackSize(stack));
    }

    public static int forShulkerBoxes(Object storage, ItemStack stack, int original) {
        if (original >= COMPRESSED_LIMIT) {
            return original;
        }
        int limit = emptyShulkerBoxLimit(stack);
        return limit > 1 && limit > original && !isAeStorage(storage) ? limit : original;
    }

    public static int forPhysicalStorage(Object storage, ItemStack stack, int original) {
        if (original >= COMPRESSED_LIMIT) {
            return original;
        }
        if (enabledFor(stack)) {
            return isAeStorage(storage) ? original : COMPRESSED_LIMIT;
        }
        return forShulkerBoxes(storage, stack, original);
    }

    public static boolean isOversizedPhysicalStack(ItemStack stack) {
        return stack.getCount() > stack.getMaxStackSize()
                && (compressionRule(stack) != null || isEmptyVanillaShulkerBox(stack));
    }

    public static boolean isEmptyVanillaShulkerBox(ItemStack stack) {
        return isVanillaShulkerBox(stack) && hasEmptyContents(stack);
    }

    private static boolean isVanillaShulkerBox(ItemStack stack) {
        // Modded storage items can keep contents in components specific to their mod.
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock box
                && ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.BLOCK.getKey(box).getNamespace());
    }

    private static boolean hasEmptyContents(ItemStack stack) {
        if (stack.has(DataComponents.CONTAINER_LOOT)
                || stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                        .nonEmptyItems().iterator().hasNext()) {
            return false;
        }
        var blockData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return blockData == null || !blockData.contains("LootTable") && (!blockData.contains("Items")
                || blockData.copyTag().get("Items") instanceof ListTag items && items.isEmpty());
    }

    private static int emptyShulkerBoxLimit(ItemStack stack) {
        if (!isVanillaShulkerBox(stack)) {
            return 1;
        }
        var rule = CarpetSettings.stackableShulkerBoxes;
        String value = rule.value();
        if (EffectiveSide.get().isClient()) {
            value = ClientRuleCache.text(rule.name, value);
        }
        value = value.strip();
        if (value.equalsIgnoreCase("false") || !hasEmptyContents(stack)) {
            return 1;
        }
        if (value.equalsIgnoreCase("true")) {
            return COMPRESSED_LIMIT;
        }
        try {
            int limit = Integer.parseInt(value);
            return limit >= 2 && limit <= COMPRESSED_LIMIT ? limit : 1;
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private static boolean enabledFor(ItemStack stack) {
        Setting<Boolean> rule = compressionRule(stack);
        return rule != null && enabled(rule);
    }

    private static Setting<Boolean> compressionRule(ItemStack stack) {
        if (stack.is(Items.EGG)) {
            return CarpetSettings.compressedEggs;
        }
        if (stack.is(Items.ENDER_PEARL)) {
            return CarpetSettings.compressedPearl;
        }
        return stack.is(Items.BUCKET) ? CarpetSettings.compressedBucket : null;
    }

    private static boolean enabled(Setting<Boolean> rule) {
        return EffectiveSide.get().isClient() ? ClientRuleCache.bool(rule.name, rule.value()) : rule.value();
    }

    private static boolean isAeStorage(Object storage) {
        return AE_STORAGE.get(storage.getClass());
    }
}
