package neoforge_carpet.rules.compat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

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
    public static ItemStack replacement(Mob mob, EquipmentSlot slot, Object rarity) {
        return replacementFor(mob, slot, materialFor(rarity, mob.level()));
    }

    /** Builds vanilla equipment for the slot from a fixed material. */
    public static ItemStack replacementFor(Mob mob, EquipmentSlot slot, String material) {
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
        return new ItemStack(block);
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
