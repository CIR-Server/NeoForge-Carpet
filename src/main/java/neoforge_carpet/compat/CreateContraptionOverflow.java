package neoforge_carpet.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

public final class CreateContraptionOverflow {
    private static final int RETRY_DELAY = 4;

    private CreateContraptionOverflow() {
    }

    public static boolean pauseBeforeBreaking(Object behaviour, Object context) {
        if (!CarpetSettings.createContraptionOverflow.value().equals("pause")) {
            return false;
        }
        Access api = Access.INSTANCE;
        if (api == null || !api.drill.isInstance(behaviour) && !api.saw.isInstance(behaviour)) {
            return false;
        }
        try {
            if (!(api.world.get(context) instanceof ServerLevel level) || !level.getServer().isSameThread()
                    || !api.collectsIntoStorage()) {
                return false;
            }
            Object storage = api.storage.invoke(api.contraption.get(context));
            var inventory = (IItemHandler) api.items.invoke(storage);
            if (inventory.getSlots() == 0 || hasSpace(inventory)) {
                return false;
            }
            // Retry the same native breaking operation after the storage has had time to unload.
            api.stall.setBoolean(context, true);
            ((CompoundTag) api.data.get(context)).putInt("TicksUntilNextProgress", RETRY_DELAY);
            return true;
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Could not check a Create contraption's mounted storage", ex);
            return false;
        }
    }

    /** Called only by mounted actors, after Create has tried every available inventory. */
    public static ItemStack afterInsert(IItemHandler storage, ItemStack remainder, boolean simulate,
                                        MovementContext context) {
        if (simulate || remainder.isEmpty() || !CarpetSettings.createContraptionOverflow.value().equals("voidSameId")
                || context == null || !(context.world instanceof ServerLevel level) || !level.getServer().isSameThread()
                || context.contraption == null) return remainder;
        var manager = context.contraption.getStorage();
        if (manager == null || manager.getAllItems() != storage) return remainder;
        // External attachments alone (e.g. a minecart) must never authorize destruction.
        var mounted = manager.getMountedItems();
        if (mounted == null || mounted.getSlots() == 0) return remainder;
        boolean matched = false;
        int slots = mounted.getSlots();
        for (int i = 0; i < slots; i++) {
            int limit = mounted.getSlotLimit(i);
            if (limit <= 0) continue;
            ItemStack existing = mounted.getStackInSlot(i);
            // A filter rejecting this stack is not evidence that storage is full.
            if (existing.isEmpty() || existing.getCount() < Math.min(limit, existing.getMaxStackSize())) {
                return remainder;
            }
            if (!matched && existing.is(remainder.getItem())) matched = true;
        }
        // Never shrink an inventory stack or touch anything that was already stored.
        return matched ? ItemStack.EMPTY : remainder;
    }

    private static boolean hasSpace(IItemHandler inventory) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            int limit = inventory.getSlotLimit(slot);
            if (limit <= 0) {
                continue;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < limit
                    && inventory.insertItem(slot, stack.copyWithCount(1), true).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private record Access(Class<?> drill, Class<?> saw, Field world, Field contraption, Field data, Field stall,
                          Method storage, Method items, Method serverConfig, Field kinetics, Field collect, Method flag) {
        private static final Access INSTANCE = load();

        boolean collectsIntoStorage() throws ReflectiveOperationException {
            return (boolean) flag.invoke(collect.get(kinetics.get(serverConfig.invoke(null))));
        }

        private static Access load() {
            try {
                String create = "com.simibubi.create.";
                Class<?> actions = Class.forName(create + "content.contraptions.behaviour.MovementContext");
                Class<?> contraption = Class.forName(create + "content.contraptions.Contraption");
                Class<?> storage = Class.forName(create + "content.contraptions.MountedStorageManager");
                Class<?> server = Class.forName(create + "infrastructure.config.CServer");
                Class<?> kinetics = Class.forName(create + "infrastructure.config.CKinetics");
                Field collect = kinetics.getField("moveItemsToStorage");
                return new Access(Class.forName(create + "content.kinetics.drill.DrillMovementBehaviour"),
                        Class.forName(create + "content.kinetics.saw.SawMovementBehaviour"),
                        actions.getField("world"), actions.getField("contraption"),
                        actions.getField("data"), actions.getField("stall"), contraption.getMethod("getStorage"),
                        storage.getMethod("getAllItems"), Class.forName(create + "infrastructure.config.AllConfigs").getMethod("server"),
                        server.getField("kinetics"), collect, collect.getType().getMethod("get"));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Create's mounted storage API is unavailable for overflow control", ex);
                return null;
            }
        }
    }
}
