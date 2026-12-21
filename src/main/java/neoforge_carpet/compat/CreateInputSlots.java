package neoforge_carpet.compat;

import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper;
import java.util.BitSet;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * One occupancy index per physical store, shared by all faces and consumers.
 * No retained world, block entity, stack or list of listeners. Only known
 * storage implementations whose writes we can observe opt into this path.
 */
public final class CreateInputSlots {
    public interface Part extends IItemHandler {
        CreateInputSlots carpet$index();
        int carpet$offset();
        void carpet$bind(CreateInputSlots index, int offset);
    }

    public interface Combined {
        IItemHandlerModifiable[] carpet$parts();
    }

    public interface Source {
        CreateInputSlots carpet$inputs();
    }

    public interface Depot {
        int carpet$activeSlots();
    }

    private final BitSet occupied;
    private final int size;
    private boolean retired;
    private long revision;

    private CreateInputSlots(int size) {
        this.size = size;
        occupied = new BitSet(size);
    }

    public boolean valid() { return !retired; }
    public void retire() { retired = true; }
    public long revision() { return revision; }
    public boolean empty() { return occupied.isEmpty(); }
    public int end() { return occupied.length(); }

    public void changed(int slot, ItemStack stack) {
        // A noncanonical zero-count stack could grow in place. Keep it as a candidate.
        occupied.set(slot, stack != ItemStack.EMPTY);
        revision++;
    }

    private void bind(Part part, int offset) {
        part.carpet$bind(this, offset);
        for (int i = 0; i < part.getSlots(); i++) changed(offset + i, part.getStackInSlot(i));
    }

    public static CreateInputSlots buffer(Part part) {
        var current = part.carpet$index();
        if (current != null && current.valid()) return current;
        var result = new CreateInputSlots(part.getSlots());
        result.bind(part, 0);
        return result;
    }

    public static CreateInputSlots connect(Combined combined, int slots) {
        var parts = combined.carpet$parts();
        if (parts.length == 0 || !(parts[0] instanceof Part first)) return null;
        // CDG can rebuild its capability for each side. Reuse the index only
        // if every part is still attached in the very same physical order.
        var existing = first.carpet$index();
        boolean same = existing != null && existing.valid() && existing.size == slots;
        int offset = 0;
        for (var member : parts) {
            if (!(member instanceof Part part)) return null;
            same &= part.carpet$index() == existing && part.carpet$offset() == offset;
            offset += member.getSlots();
        }
        if (offset != slots) return null;
        if (same) return existing;
        var result = new CreateInputSlots(slots);
        offset = 0;
        for (var member : parts) {
            result.bind((Part) member, offset);
            offset += member.getSlots();
        }
        return result;
    }

    private static CreateInputSlots forMachine(SmartBlockEntity machine, IItemHandler inventory) {
        if (!(inventory instanceof Source source)) return null;
        if (!(machine instanceof FunnelBlockEntity && CarpetSettings.createBetterFunnel.value())
                && !(machine instanceof ChuteBlockEntity && CarpetSettings.createBetterChute.value())) return null;
        if (!(machine.getLevel() instanceof ServerLevel level) || machine.isVirtual()
                || machine.isRemoved() || machine.isChunkUnloaded() || !level.getServer().isSameThread()) return null;
        var pos = machine.getBlockPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntities().get(pos) != machine) return null;
        return source.carpet$inputs();
    }

    /** Only used at input sites. Chutes reuse the same tracker for output. */
    public static final class Watch {
        private CreateInputSlots last;
        private Item checked;
        private boolean missing;
        private long revision;

        public boolean waiting(SmartBlockEntity machine, IItemHandler inventory, VersionedInventoryTrackerBehaviour tracker) {
            var current = forMachine(machine, inventory);
            if (current == null) {
                last = null;
                return false;
            }
            // A raw write can bypass VersionedInventoryWrapper.incrementVersion().
            if (current != last || revision != current.revision()) {
                tracker.reset();
                last = current;
                revision = current.revision();
                checked = null;
            }
            if (current.empty()) return true;
            // Native vault interfaces already remember failed extractions.
            // CDG exposes a facade that Create's version tracker cannot see.
            if (inventory instanceof VersionedInventoryWrapper) return false;
            var filter = machine.getBehaviour(FilteringBehaviour.TYPE);
            if (filter == null || filter.getClass() != FilteringBehaviour.class || !filter.isActive()) return false;
            var wanted = filter.getFilter();
            if (wanted.isEmpty() || wanted.getItem() instanceof FilterItem || PackageItem.isPackage(wanted)) return false;
            if (checked != wanted.getItem()) {
                checked = wanted.getItem();
                missing = true;
                for (int i = current.occupied.nextSetBit(0); i >= 0; i = current.occupied.nextSetBit(i + 1)) {
                    var candidate = inventory.getStackInSlot(i);
                    if (candidate.isEmpty() || filter.test(candidate)) {
                        missing = false;
                        break;
                    }
                }
            }
            return missing;
        }
    }

    public static IItemHandler window(SmartBlockEntity machine, IItemHandler inventory) {
        var index = forMachine(machine, inventory);
        if (index == null) return inventory;
        return new Window(inventory, index);
    }

    /** Preserve storage-specific stack limits when Create reads through an extraction window. */
    public static IItemHandler physical(IItemHandler inventory) {
        return inventory instanceof Window window ? window.source : inventory;
    }

    // Called at the loop comparison in ItemHelper.extract. Slot numbers always
    // refer to the physical inventory, including across exact-mode retries.
    // A nested insert behind the cursor becomes visible on the next pass. One
    // ahead is observed on the next iteration, just as in the unmodified loop.
    public static int nextSlot(IItemHandler inventory, int slot) {
        if (!(inventory instanceof Window window) || !window.index.valid()) return slot;
        int next = window.index.occupied.nextSetBit(slot);
        if (next == slot || !window.current()) return slot;
        return next < 0 ? window.index.size : next;
    }

    private record Window(IItemHandler source, CreateInputSlots index) implements IItemHandler {
        boolean current() {
            return index.valid() && ((Source) source).carpet$inputs() == index;
        }
        @Override public int getSlots() { return current() ? index.end() : source.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) {
            if (!index.occupied.get(slot) && current()) return ItemStack.EMPTY;
            return source.getStackInSlot(slot);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return source.extractItem(slot, amount, simulate);
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return source.insertItem(slot, stack, simulate);
        }
        @Override public int getSlotLimit(int slot) { return source.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return source.isItemValid(slot, stack); }
    }
}
