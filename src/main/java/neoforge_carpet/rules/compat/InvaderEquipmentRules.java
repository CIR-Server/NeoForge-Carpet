package neoforge_carpet.rules.compat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/** Shared parsing and vanilla-replacement logic for Apotheosis invader mod gear rules. */
public final class InvaderEquipmentRules {
    private static final Gson GSON = new Gson();
    private static final TagKey<Item> CURIO_TAG = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", "curio"));

    private InvaderEquipmentRules() {
    }

    /** false = off; true = every non-minecraft namespace; otherwise a JSON string array. */
    public static boolean blocks(String setting, ItemStack stack) {
        String raw = setting == null ? "false" : setting.strip();
        if (raw.equals("false") || raw.isEmpty() || stack.isEmpty()) {
            return false;
        }
        String namespace = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
        if (namespace.equals("minecraft")) {
            return false;
        }
        if (raw.equals("true")) {
            // "All mods" must not touch Apotheosis' own items or Curios trinkets.
            return !namespace.equals("apotheosis") && !stack.is(CURIO_TAG);
        }
        for (String id : mods(raw)) {
            if (id.equals(namespace)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> mods(String setting) {
        String raw = setting == null ? "false" : setting.strip();
        if (raw.equals("false") || raw.isEmpty() || raw.equals("true")) {
            return List.of();
        }
        try {
            JsonElement element = JsonParser.parseString(raw);
            if (!element.isJsonArray()) {
                return List.of();
            }
            List<String> result = new ArrayList<>();
            for (JsonElement value : element.getAsJsonArray()) {
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    result.add(value.getAsString());
                }
            }
            return result;
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    public static boolean contains(String setting, String modId) {
        return mods(setting).contains(modId);
    }

    public static String append(String setting, String modId) {
        JsonArray array = new JsonArray();
        for (String existing : mods(setting)) {
            array.add(existing);
        }
        array.add(modId);
        return GSON.toJson(array);
    }

    /** Builds vanilla equipment for the slot, scaled by the invader's LootRarity. */
    public static ItemStack replacement(Mob mob, EquipmentSlot slot, Object rarity, ItemStack original) {
        String material = materialFor(rarity, mob.level());
        ItemStack deeperDarker = deeperDarkerReplacement(mob, slot, material, original);
        if (deeperDarker != null) {
            return deeperDarker;
        }
        return replacementFor(mob, slot, material, original);
    }

    /** Builds vanilla equipment for the slot from a fixed material. */
    public static ItemStack replacementFor(Mob mob, EquipmentSlot slot, String material) {
        return replacementFor(mob, slot, material, ItemStack.EMPTY);
    }

    /**
     * Builds the replacement item and copies every data component from the
     * original stack (affixes, enchantments, custom data, attribute modifiers),
     * preserving count and current damage where the target supports it.
     */
    public static ItemStack replacementFor(Mob mob, EquipmentSlot slot, String material, ItemStack original) {
        String item;
        switch (slot) {
            case HEAD -> item = material + "_helmet";
            case CHEST -> item = material + "_chestplate";
            case LEGS -> item = material + "_leggings";
            case FEET -> item = material + "_boots";
            case OFFHAND -> item = "shield";
            case MAINHAND -> item = material + (mob.getRandom().nextBoolean() ? "_sword" : "_axe");
            default -> {
                return ItemStack.EMPTY;
            }
        }
        var block = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(item));
        if (block == net.minecraft.world.item.Items.AIR) {
            return original;
        }
        return copyFrom(original, new ItemStack(block, Math.max(1, original.getCount())));
    }

    /**
     * Deeper and Darker armor is only used when the mod is installed on the
     * server. It is a gameplay mod whose client and server versions are kept in
     * sync by the modpack. Highest rarity gets Warden, diamond gets Resonarium;
     * other slots and lower rarities stay vanilla.
     */
    private static ItemStack deeperDarkerReplacement(Mob mob, EquipmentSlot slot, String material,
                                                     ItemStack original) {
        if (!ModList.get().isLoaded("deeperdarker")) {
            return null;
        }
        String set = switch (material) {
            case "netherite" -> "warden";
            case "diamond" -> "resonarium";
            default -> null;
        };
        if (set == null) {
            return null;
        }
        String suffix = switch (slot) {
            case HEAD -> "helmet";
            case CHEST -> "chestplate";
            case LEGS -> "leggings";
            case FEET -> "boots";
            default -> null;
        };
        if (suffix == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("deeperdarker", set + "_" + suffix));
        if (item == Items.AIR) {
            return null;
        }
        return copyFrom(original, new ItemStack(item, Math.max(1, original.getCount())));
    }

    private static ItemStack copyFrom(ItemStack original, ItemStack replacement) {
        if (original.isEmpty()) {
            return replacement;
        }
        replacement.applyComponents(original.getComponentsPatch());
        stripInherent(original, replacement);
        if (replacement.isDamageableItem()) {
            replacement.setDamageValue(Math.min(replacement.getDamageValue(),
                    Math.max(0, replacement.getMaxDamage() - 1)));
        }
        return replacement;
    }

    /** Reads a mob slot's current drop chance before the item is replaced. */
    public static float dropChance(Mob mob, EquipmentSlot slot) {
        try {
            var method = Mob.class.getDeclaredMethod("getEquipmentDropChance", EquipmentSlot.class);
            method.setAccessible(true);
            return (float) method.invoke(mob, slot);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0.0F;
        }
    }

    /** Restores the old drop chance after setItemSlot, including 2.0 guaranteed drops. */
    public static void restoreDropChance(Mob mob, EquipmentSlot slot, float chance) {
        if (chance > 0.0F) {
            mob.setDropChance(slot, chance);
        }
    }

    /** True when the stack carries Apotheosis rolled affixes. */
    public static boolean hasAffixes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        try {
            Class<?> components = Class.forName("dev.shadowsoffire.apotheosis.Apoth$Components");
            Object value = components.getField("AFFIXES").get(null);
            if (value instanceof net.minecraft.core.component.DataComponentType<?> type) {
                return stack.has(type);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
        return false;
    }

    /** Keeps rolled affixes/enchantments but removes traits that belong to the source item. */
    private static void stripInherent(ItemStack original, ItemStack replacement) {
        replacement.remove(DataComponents.LORE);
        replacement.remove(DataComponents.CUSTOM_DATA);
        replacement.remove(DataComponents.CUSTOM_NAME);
        replacement.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        replacement.remove(DataComponents.STORED_ENCHANTMENTS);

        ItemEnchantments current = replacement.get(DataComponents.ENCHANTMENTS);
        if (current == null) {
            return;
        }
        ItemEnchantments defaults = new ItemStack(original.getItem()).get(DataComponents.ENCHANTMENTS);
        ItemEnchantments.Mutable filtered = new ItemEnchantments.Mutable(current);
        if (defaults != null) {
            filtered.removeIf(enchantment -> defaults.getLevel(enchantment) > 0);
        }
        ItemEnchantments result = filtered.toImmutable();
        if (result.isEmpty()) {
            replacement.remove(DataComponents.ENCHANTMENTS);
        } else {
            replacement.set(DataComponents.ENCHANTMENTS, result);
        }
    }

    /**
     * Changes only the material of a netherite item: the diamond counterpart
     * inherits every data component (affixes, enchantments, custom data,
     * attribute modifiers) and the current damage value. Equipment drop chances
     * live on the mob's slot and are not touched by this method.
     */
    public static ItemStack diamondCopyOf(ItemStack original) {
        if (original.isEmpty()) {
            return original;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(original.getItem());
        String path = id.getPath();
        if (!path.contains("netherite")) {
            return original;
        }
        String diamondPath = path.replace("netherite", "diamond");
        ResourceLocation diamondId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), diamondPath);
        var diamond = BuiltInRegistries.ITEM.get(diamondId);
        if (diamond == null || diamond == net.minecraft.world.item.Items.AIR) {
            return original;
        }
        ItemStack copy = new ItemStack(diamond, original.getCount());
        copy.applyComponents(original.getComponentsPatch());
        if (copy.isDamageableItem()) {
            copy.setDamageValue(Math.min(copy.getDamageValue(), Math.max(0, copy.getMaxDamage() - 1)));
        }
        return copy;
    }

    private static String materialFor(Object rarity, Level level) {
        int index = 0;
        if (rarity != null) {
            try {
                index = (int) rarity.getClass().getMethod("sortIndex").invoke(rarity);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        String material;
        if (index >= 4) {
            material = "netherite";
        } else if (index >= 2) {
            material = "diamond";
        } else {
            material = "iron";
        }
        String nether = CarpetSettings.mobSpawnNetheriteGear.value();
        boolean netheriteBlocked = nether.equals("true")
                || (nether.equals("exceptNether") && level.dimension() != Level.NETHER);
        return material.equals("netherite") && netheriteBlocked ? "diamond" : material;
    }
}
