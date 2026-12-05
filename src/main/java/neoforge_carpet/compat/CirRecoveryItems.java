package neoforge_carpet.compat;

import java.lang.ref.WeakReference;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The native CIR bin's item list. Each menu view has fixed slot offsets, while views
 * share the same batches so a claim is immediately reflected in every view.
 */
public final class CirRecoveryItems extends AbstractList<ItemStack> {
    private static WeakReference<CirRecoveryItems> current = new WeakReference<>(null);

    private final List<Batch> batches;
    private final int[] ends;
    private final int size;
    private final long latestExpiry;
    private long nextExpiry;

    private CirRecoveryItems(List<Batch> batches) {
        this.batches = List.copyOf(batches);
        ends = new int[batches.size()];
        int count = 0;
        long first = Long.MAX_VALUE;
        long last = 0;
        for (int index = 0; index < batches.size(); index++) {
            Batch batch = batches.get(index);
            count += batch.size;
            ends[index] = count;
            first = Math.min(first, batch.expiresAt);
            last = Math.max(last, batch.expiresAt);
        }
        size = count;
        nextExpiry = first;
        latestExpiry = last;
    }

    public static CirRecoveryItems append(List<ItemStack> items, long expiresAt) {
        long now = System.currentTimeMillis();
        var retained = new ArrayList<Batch>();
        CirRecoveryItems prior = current.get();
        if (prior != null) {
            for (Batch batch : prior.batches) {
                if (batch.hasItems(now)) {
                    retained.add(batch);
                }
            }
        }
        var added = new Batch(items, expiresAt);
        if (added.hasItems(now)) {
            retained.add(added);
        }
        var view = new CirRecoveryItems(retained);
        current = new WeakReference<>(view);
        return view;
    }

    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 == 0) {
            CirRecoveryItems view = current.get();
            if (view != null) {
                view.releaseExpired(System.currentTimeMillis());
            }
        }
    }

    public static void clearSession() {
        CirRecoveryItems view = current.get();
        if (view != null) {
            view.batches.forEach(Batch::clear);
        }
        current.clear();
    }

    public static void resetNativeBin() {
        try {
            Class.forName("com.cirserver.createciraddition.cleanup.TrashBin").getMethod("clear").invoke(null);
        } catch (ReflectiveOperationException | LinkageError ex) {
            NeoForgeCarpet.LOGGER.warn("Could not reset the Create CIR Addition recovery bin", ex);
        } finally {
            clearSession();
        }
    }

    private void releaseExpired(long now) {
        if (now < nextExpiry) {
            return;
        }
        nextExpiry = Long.MAX_VALUE;
        for (Batch batch : batches) {
            if (batch.hasItems(now)) {
                nextExpiry = Math.min(nextExpiry, batch.expiresAt);
            }
        }
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= latestExpiry;
    }

    public int remainingSeconds() {
        long remaining = latestExpiry - System.currentTimeMillis();
        return remaining > 0 ? (int) ((remaining + 999) / 1000L) : 0;
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public ItemStack get(int index) {
        int batch = batchIndex(index);
        return batches.get(batch).get(slotWithin(batch, index));
    }

    @Override
    public ItemStack set(int index, ItemStack stack) {
        int batch = batchIndex(index);
        return batches.get(batch).set(slotWithin(batch, index), stack);
    }

    private int batchIndex(int index) {
        Objects.checkIndex(index, size);
        int batch = Arrays.binarySearch(ends, index + 1);
        return batch >= 0 ? batch : -batch - 1;
    }

    private int slotWithin(int batch, int index) {
        return batch == 0 ? index : index - ends[batch - 1];
    }

    private static final class Batch {
        private final int size;
        private final long expiresAt;
        private List<ItemStack> items;
        private int unclaimed;

        private Batch(List<ItemStack> items, long expiresAt) {
            this.items = items;
            size = items.size();
            this.expiresAt = expiresAt;
            for (ItemStack item : items) {
                if (!item.isEmpty()) {
                    unclaimed++;
                }
            }
        }

        private synchronized boolean hasItems(long now) {
            if (now >= expiresAt || unclaimed == 0) {
                clear();
            }
            return items != null;
        }

        private synchronized ItemStack get(int slot) {
            return hasItems(System.currentTimeMillis()) ? items.get(slot) : ItemStack.EMPTY;
        }

        private synchronized ItemStack set(int slot, ItemStack stack) {
            if (!hasItems(System.currentTimeMillis())) {
                return ItemStack.EMPTY;
            }
            ItemStack old = items.set(slot, stack);
            if (old.isEmpty() != stack.isEmpty()) {
                unclaimed += stack.isEmpty() ? -1 : 1;
            }
            if (unclaimed == 0) {
                clear();
            }
            return old;
        }

        private synchronized void clear() {
            items = null;
            unclaimed = 0;
        }
    }
}
