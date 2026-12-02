package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CuriosEquipment {
    private static final String API = "top.theillusivec4.curios.api.";
    private static final Access ACCESS = load();

    private CuriosEquipment() {
    }

    static List<Accessory> getSlots(CarpetPlayer bot) {
        if (ACCESS == null) {
            return List.of();
        }
        try {
            List<Accessory> slots = new ArrayList<>();
            for (var entry : ACCESS.inventory(bot).entrySet()) {
                String identifier = (String) entry.getKey();
                Object group = entry.getValue();
                IItemHandlerModifiable stacks = ACCESS.stacks(group);
                for (int i = 0; i < stacks.getSlots(); i++) {
                    slots.add(new Accessory(identifier, group, stacks, i));
                }
            }
            return slots;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Curios equipment inventory is unavailable", ex);
        }
    }

    static boolean isCurrent(CarpetPlayer bot, List<Accessory> slots) {
        if (slots.isEmpty()) {
            return true;
        }
        try {
            Map<?, ?> groups = ACCESS.inventory(bot);
            for (Accessory slot : slots) {
                if (groups.get(slot.name) != slot.group || ACCESS.stacks(slot.group) != slot.stacks || !slot.available()) {
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Curios equipment slots could not be checked", ex);
        }
    }

    public static ResourceLocation slotIcon(String identifier) {
        if (ACCESS == null) {
            return null;
        }
        try {
            return (ResourceLocation) ACCESS.slotIcon.invoke(null, identifier);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Curios slot icon is unavailable", ex);
        }
    }

    record Accessory(String name, Object group, IItemHandlerModifiable stacks, int index) {
        boolean available() {
            return index < stacks.getSlots();
        }

        Slot createSlot(CarpetPlayer bot, int x, int y) {
            try {
                return (Slot) ACCESS.slot.newInstance(bot, stacks, index, name, x, y, ACCESS.renders.invoke(group),
                        ACCESS.activeStates.invoke(group), ACCESS.canToggleRendering.invoke(group), false, false);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Curios equipment slot could not be created", ex);
            }
        }
    }

    private static Access load() {
        if (!ModList.get().isLoaded("curios")) {
            return null;
        }
        try {
            return new Access();
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Curios equipment API is unavailable", ex);
            return null;
        }
    }

    private static final class Access {
        private final Class<?> api = Class.forName(API + "CuriosApi");
        private final Class<?> stackGroup = Class.forName(API + "type.inventory.ICurioStacksHandler");
        private final Method inventory = api.getMethod("getCuriosInventory", LivingEntity.class);
        private final Method groups = Class.forName(API + "type.capability.ICuriosItemHandler").getMethod("getCurios");
        private final Method getStacks = stackGroup.getMethod("getStacks");
        private final Method renders = stackGroup.getMethod("getRenders");
        private final Method activeStates = stackGroup.getMethod("getActiveStates");
        private final Method canToggleRendering = stackGroup.getMethod("canToggleRendering");
        private final Method slotIcon = api.getMethod("getSlotIcon", String.class);
        private final Constructor<?> slot = Class.forName("top.theillusivec4.curios.common.inventory.CurioSlot")
                .getConstructor(Player.class, Class.forName(API + "type.inventory.IDynamicStackHandler"),
                        int.class, String.class, int.class, int.class, NonNullList.class, List.class,
                        boolean.class, boolean.class, boolean.class);

        private Access() throws ReflectiveOperationException {
        }

        private Map<?, ?> inventory(CarpetPlayer bot) throws ReflectiveOperationException {
            Object handler = ((Optional<?>) inventory.invoke(null, bot)).orElse(null);
            return handler == null ? Map.of() : (Map<?, ?>) groups.invoke(handler);
        }

        private IItemHandlerModifiable stacks(Object group) throws ReflectiveOperationException {
            return (IItemHandlerModifiable) getStacks.invoke(group);
        }
    }
}
