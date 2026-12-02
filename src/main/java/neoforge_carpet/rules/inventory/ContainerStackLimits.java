package neoforge_carpet.rules.inventory;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
        return forStorage(container, stack, original);
    }

    public static int forHandler(IItemHandler handler, ItemStack stack, int original) {
        if (handler instanceof InvWrapper wrapped && !isAeStorage(handler)) {
            return forContainer(wrapped.getInv(), stack, original);
        }
        if (handler instanceof ItemStackHandler || handler instanceof SidedInvWrapper) {
            return forStorage(handler, stack, original);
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

    private static int forStorage(Object storage, ItemStack stack, int original) {
        return original < COMPRESSED_LIMIT && enabledFor(stack) && !isAeStorage(storage) ? COMPRESSED_LIMIT : original;
    }

    private static boolean enabledFor(ItemStack stack) {
        if (stack.is(Items.EGG)) {
            return enabled(CarpetSettings.compressedEggs);
        }
        if (stack.is(Items.ENDER_PEARL)) {
            return enabled(CarpetSettings.compressedPearl);
        }
        return stack.is(Items.BUCKET) && enabled(CarpetSettings.compressedBucket);
    }

    private static boolean enabled(Setting<Boolean> rule) {
        return EffectiveSide.get().isClient() ? ClientRuleCache.bool(rule.name, rule.value()) : rule.value();
    }

    private static boolean isAeStorage(Object storage) {
        return AE_STORAGE.get(storage.getClass());
    }
}
