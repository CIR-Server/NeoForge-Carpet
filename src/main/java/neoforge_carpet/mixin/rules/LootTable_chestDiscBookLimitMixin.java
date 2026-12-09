package neoforge_carpet.mixin.rules;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Prevents chest loot overflow. The rolled list is trimmed before slot
 * distribution, so UsefulLuck table duplication and Apotheosis modifiers
 * cannot push other items out. A post-fill pass is a safety net.
 */
@Mixin(LootTable.class)
abstract class LootTable_chestDiscBookLimitMixin {
    @ModifyVariable(method = "fill", at = @At("STORE"), ordinal = 0)
    private ObjectArrayList<ItemStack> neoforgeCarpet$trimBeforeDistribution(ObjectArrayList<ItemStack> items) {
        if (CarpetSettings.preventLootOverflow.value()) {
            RandomSource random = RandomSource.create();
            Set<Item> guaranteed = neoforgeCarpet$guaranteedItems((LootTable) (Object) this);
            trimList(items, random, stack -> stack.has(DataComponents.JUKEBOX_PLAYABLE), 1, guaranteed);
            trimList(items, random, stack -> stack.is(Items.ENCHANTED_BOOK), 2, guaranteed);
            trimGems(items, random, guaranteed);
            trimEquipment(items, random, guaranteed);
            trimNamespaces(items, random, guaranteed);
        }
        return items;
    }

    @Inject(method = "fill", at = @At("RETURN"))
    private void neoforgeCarpet$limitChestLoot(Container container, LootParams params, long seed,
                                               CallbackInfo ci) {
        if (!CarpetSettings.preventLootOverflow.value()) {
            return;
        }
        RandomSource random = RandomSource.create(seed);
        Set<Item> guaranteed = neoforgeCarpet$guaranteedItems((LootTable) (Object) this);
        trim(container, random, stack -> stack.has(DataComponents.JUKEBOX_PLAYABLE), 1, guaranteed);
        trim(container, random, stack -> stack.is(Items.ENCHANTED_BOOK), 2, guaranteed);
        trimGems(container, random, guaranteed);
        trimEquipment(container, random, guaranteed);
        trimNamespaces(container, random, guaranteed);
    }

    private static Class<?> loadGemItem() {
        try {
            return Class.forName("dev.shadowsoffire.apotheosis.socket.gem.GemItem");
        } catch (ClassNotFoundException | LinkageError ignored) {
            return null;
        }
    }

    private static Class<?> gemItemClass;
    private static boolean gemItemLoaded;

    private static Class<?> gemItem() {
        if (!gemItemLoaded) {
            gemItemLoaded = true;
            gemItemClass = loadGemItem();
        }
        return gemItemClass;
    }

    private static boolean isGem(ItemStack stack) {
        Class<?> gem = gemItem();
        return gem != null && !stack.isEmpty() && gem.isInstance(stack.getItem());
    }

    private static int gemQuality(ItemStack stack) {
        if (!isGem(stack)) {
            return -1;
        }
        try {
            Object purity = gemItem().getMethod("getPurity", ItemStack.class).invoke(null, stack);
            return purity instanceof Enum<?> value ? value.ordinal() : 0;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }

    private static void trimGems(ObjectArrayList<ItemStack> items, RandomSource random, Set<Item> guaranteed) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (isGem(items.get(i)) && !guaranteed.contains(items.get(i).getItem())) {
                slots.add(i);
            }
        }
        keepBest(items, slots, 3);
    }

    private static void trimGems(Container container, RandomSource random, Set<Item> guaranteed) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (isGem(container.getItem(i)) && !guaranteed.contains(container.getItem(i).getItem())) {
                slots.add(i);
            }
        }
        slots.sort(Comparator.comparingInt((Integer i) -> gemQuality(container.getItem(i))).reversed());
        while (slots.size() > 3) {
            container.setItem(slots.remove(slots.size() - 1), ItemStack.EMPTY);
        }
    }

    private static void keepBest(ObjectArrayList<ItemStack> items, List<Integer> slots, int max) {
        slots.sort(Comparator.comparingInt((Integer i) -> gemQuality(items.get(i))).reversed());
        while (slots.size() > max) {
            items.set(slots.remove(slots.size() - 1), ItemStack.EMPTY);
        }
    }

    private static void trimNamespaces(ObjectArrayList<ItemStack> items, RandomSource random, Set<Item> guaranteed) {
        Map<String, List<List<Integer>>> groups = new HashMap<>();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty() || isGem(stack) || guaranteed.contains(stack.getItem())) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getNamespace().equals("minecraft")) {
                continue;
            }
            List<List<Integer>> byNamespace = groups.computeIfAbsent(id.getNamespace(), key -> new ArrayList<>());
            addSlotGroup(byNamespace, items, i);
        }
        trimGroups(groups, random, slot -> items.set(slot, ItemStack.EMPTY));
    }

    private static void trimNamespaces(Container container, RandomSource random, Set<Item> guaranteed) {
        Map<String, List<List<Integer>>> groups = new HashMap<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty() || isGem(stack) || guaranteed.contains(stack.getItem())) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getNamespace().equals("minecraft")) {
                continue;
            }
            List<List<Integer>> byNamespace = groups.computeIfAbsent(id.getNamespace(), key -> new ArrayList<>());
            addSlotGroup(byNamespace, container, i);
        }
        trimGroups(groups, random, slot -> container.setItem(slot, ItemStack.EMPTY));
    }

    private static void addSlotGroup(List<List<Integer>> groups, ObjectArrayList<ItemStack> items, int slot) {
        ItemStack stack = items.get(slot);
        if (stack.getMaxStackSize() > 1) {
            for (List<Integer> group : groups) {
                if (ItemStack.isSameItemSameComponents(stack, items.get(group.get(0)))) {
                    group.add(slot);
                    return;
                }
            }
        }
        List<Integer> group = new ArrayList<>();
        group.add(slot);
        groups.add(group);
    }

    private static void addSlotGroup(List<List<Integer>> groups, Container container, int slot) {
        ItemStack stack = container.getItem(slot);
        if (stack.getMaxStackSize() > 1) {
            for (List<Integer> group : groups) {
                if (ItemStack.isSameItemSameComponents(stack, container.getItem(group.get(0)))) {
                    group.add(slot);
                    return;
                }
            }
        }
        List<Integer> group = new ArrayList<>();
        group.add(slot);
        groups.add(group);
    }

    private static void trimGroups(Map<String, List<List<Integer>>> groups, RandomSource random,
                                   java.util.function.IntConsumer clear) {
        for (Map.Entry<String, List<List<Integer>>> entry : groups.entrySet()) {
            List<List<Integer>> byNamespace = entry.getValue();
            int max = switch (entry.getKey()) {
                case "create", "farmersdelight" -> 4;
                default -> 2 + random.nextInt(2);
            };
            while (byNamespace.size() > max) {
                List<Integer> removed = byNamespace.remove(random.nextInt(byNamespace.size()));
                for (int slot : removed) {
                    clear.accept(slot);
                }
            }
        }
    }

    private static Class<?> loadAffixHelper() {
        try {
            return Class.forName("dev.shadowsoffire.apotheosis.affix.AffixHelper");
        } catch (ClassNotFoundException | LinkageError ignored) {
            return null;
        }
    }

    private static boolean isVanillaEquipment(ItemStack stack) {
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft")) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof TieredItem
                || item instanceof ArmorItem
                || item instanceof ShieldItem
                || item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof TridentItem;
    }

    private static int equipmentRank(ItemStack stack) {
        int affix = affixRank(stack);
        if (affix >= 0) {
            return affix;
        }
        Item item = stack.getItem();
        if (item instanceof TieredItem tiered) {
            var tier = tiered.getTier();
            if (tier == Tiers.NETHERITE) return 5;
            if (tier == Tiers.DIAMOND) return 4;
            if (tier == Tiers.IRON) return 3;
            if (tier == Tiers.GOLD) return 2;
            if (tier == Tiers.STONE) return 1;
            if (tier == Tiers.WOOD) return 0;
        }
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (path.contains("netherite")) return 5;
        if (path.contains("diamond")) return 4;
        if (path.contains("iron") || path.equals("shield") || path.contains("trident")) return 3;
        if (path.contains("chainmail") || path.contains("gold")) return 2;
        if (path.contains("leather") || path.contains("wood") || path.contains("stone")
                || path.contains("turtle")) return 1;
        return 2;
    }

    private static Class<?> affixHelperClass;
    private static boolean affixHelperLoaded;

    private static Class<?> affixHelper() {
        if (!affixHelperLoaded) {
            affixHelperLoaded = true;
            affixHelperClass = loadAffixHelper();
        }
        return affixHelperClass;
    }

    private static int affixRank(ItemStack stack) {
        Class<?> helper = affixHelper();
        if (helper == null) {
            return -1;
        }
        try {
            Object holder = helper.getMethod("getRarity", ItemStack.class).invoke(null, stack);
            if (holder == null || !(boolean) holder.getClass().getMethod("isBound").invoke(holder)) {
                return -1;
            }
            Object rarity = holder.getClass().getMethod("get").invoke(holder);
            if (rarity == null) {
                return -1;
            }
            return 100 + (int) rarity.getClass().getMethod("sortIndex").invoke(rarity);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return -1;
        }
    }

    private static void trimEquipment(ObjectArrayList<ItemStack> items, RandomSource random, Set<Item> guaranteed) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (isVanillaEquipment(items.get(i)) && !guaranteed.contains(items.get(i).getItem())) {
                slots.add(i);
            }
        }
        java.util.Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        slots.sort(Comparator.comparingInt((Integer i) -> equipmentRank(items.get(i))).reversed());
        while (slots.size() > 3) {
            items.set(slots.remove(slots.size() - 1), ItemStack.EMPTY);
        }
    }

    private static void trimEquipment(Container container, RandomSource random, Set<Item> guaranteed) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (isVanillaEquipment(container.getItem(i)) && !guaranteed.contains(container.getItem(i).getItem())) {
                slots.add(i);
            }
        }
        java.util.Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        slots.sort(Comparator.comparingInt((Integer i) -> equipmentRank(container.getItem(i))).reversed());
        while (slots.size() > 3) {
            container.setItem(slots.remove(slots.size() - 1), ItemStack.EMPTY);
        }
    }

    private static Set<Item> neoforgeCarpet$guaranteedItems(LootTable table) {
        Set<Item> items = new HashSet<>();
        try {
            Field poolsField = LootTable.class.getDeclaredField("pools");
            poolsField.setAccessible(true);
            Object poolsValue = poolsField.get(table);
            if (!(poolsValue instanceof List<?> pools)) {
                return items;
            }
            for (Object value : pools) {
                if (!(value instanceof LootPool pool)) {
                    continue;
                }
                Field conditionsField = LootPool.class.getDeclaredField("conditions");
                conditionsField.setAccessible(true);
                if (!((List<?>) conditionsField.get(pool)).isEmpty()) {
                    continue;
                }
                Field entriesField = LootPool.class.getDeclaredField("entries");
                entriesField.setAccessible(true);
                List<?> entries = (List<?>) entriesField.get(pool);
                if (entries.size() != 1 || !(entries.get(0) instanceof LootItem itemEntry)) {
                    continue;
                }
                Field entryConditionsField = LootPoolEntryContainer.class.getDeclaredField("conditions");
                entryConditionsField.setAccessible(true);
                if (!((List<?>) entryConditionsField.get(itemEntry)).isEmpty()) {
                    continue;
                }
                Field itemField = LootItem.class.getDeclaredField("item");
                itemField.setAccessible(true);
                Object holder = itemField.get(itemEntry);
                Object item = holder.getClass().getMethod("value").invoke(holder);
                if (item instanceof Item itemValue) {
                    items.add(itemValue);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return items;
    }

    private static void trimList(ObjectArrayList<ItemStack> items, RandomSource random,
                                 java.util.function.Predicate<ItemStack> match, int max, Set<Item> guaranteed) {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (match.test(items.get(i)) && !guaranteed.contains(items.get(i).getItem())) {
                indices.add(i);
            }
        }
        while (indices.size() > max) {
            items.set(indices.remove(random.nextInt(indices.size())), ItemStack.EMPTY);
        }
    }

    private static void trim(Container container, RandomSource random,
                             java.util.function.Predicate<ItemStack> match, int max, Set<Item> guaranteed) {
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty() && match.test(stack) && !guaranteed.contains(stack.getItem())) {
                slots.add(slot);
            }
        }
        while (slots.size() > max) {
            container.setItem(slots.remove(random.nextInt(slots.size())), ItemStack.EMPTY);
        }
    }
}
