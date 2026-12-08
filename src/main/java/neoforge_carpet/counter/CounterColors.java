package neoforge_carpet.counter;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.fml.ModList;

/**
 * Resolves the display colour for a counted item. Apotheosis rarities are read
 * per stack, so items with the same id but different rarities are separate rows.
 */
final class CounterColors {
    private static final int WHITE = 0xFFFFFF;
    private static final ConcurrentMap<Item, Key> BASE_CACHE = new ConcurrentHashMap<>();

    private CounterColors() {
    }

    record Key(Item item, String variant, int color) {
    }

    static Key key(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        int explicit = explicitColor(id.getNamespace(), id.getPath());
        if (explicit != 0) {
            return new Key(stack.getItem(), "", explicit);
        }
        RarityInfo apotheosis = ApotheosisRarity.of(stack);
        if (apotheosis != null) {
            return new Key(stack.getItem(), "apotheosis:" + apotheosis.id(), apotheosis.color());
        }
        Item item = stack.getItem();
        return BASE_CACHE.computeIfAbsent(item, CounterColors::baseKey);
    }

    private static Key baseKey(Item item) {
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (token(path, "industrial_iron")) {
            return key(item, WHITE);
        }
        Integer special = specialColor(path);
        if (special != null) {
            return key(item, special);
        }
        if (isMaterialBody(path)) {
            Integer material = materialColor(path);
            if (material != null) {
                return key(item, material);
            }
        }
        Rarity rarity = new ItemStack(item).getRarity();
        if (rarity != Rarity.COMMON && rarity.color().getColor() != null) {
            return key(item, rarity.color().getColor());
        }
        Integer material = materialColor(path);
        return key(item, material == null ? WHITE : material);
    }

    private static Key key(Item item, int color) {
        return new Key(item, "", color);
    }

    private static int explicitColor(String namespace, String path) {
        if (namespace.equals("apotheosis") && path.equals("gem_dust")) {
            return 0x9992D2;
        }
        if (path.contains("rose_quartz")) {
            return path.equals("rose_quartz") ? 0xBE7382 : 0xD2657B;
        }
        if (path.contains("leaf")) {
            return 0x6FCF6F;
        }
        return 0;
    }

    private static Integer specialColor(String path) {
        if (token(path, "andesite")) {
            return 0xB8B8C0;
        }
        if (token(path, "fluix")) {
            return 0xB06CE8;
        }
        if (token(path, "certus")) {
            return 0xA8E8F0;
        }
        if (token(path, "overload")) {
            return 0xFF6FB5;
        }
        if (token(path, "pigmee")) {
            return 0xFF8FC8;
        }
        return null;
    }

    private static Integer materialColor(String path) {
        if (path.contains("oxidized_copper")) {
            return 0x4F9F83;
        }
        if (path.contains("weathered_copper")) {
            return 0x7FB89A;
        }
        if (path.contains("exposed_copper")) {
            return 0xD99A78;
        }
        if (token(path, "copper")) {
            return 0xE57E5E;
        }
        if (token(path, "iron")) {
            return 0xC8A078;
        }
        if (token(path, "ancient_debris") || token(path, "netherite")) {
            return 0x7A6E73;
        }
        if (token(path, "diamond")) {
            return 0x6FE0D8;
        }
        if (token(path, "emerald")) {
            return 0x58E08A;
        }
        if (token(path, "redstone")) {
            return 0xC0392B;
        }
        if (token(path, "lapis")) {
            return 0x3B5BC8;
        }
        if (token(path, "amethyst")) {
            return 0xB07CE8;
        }
        if (token(path, "coal")) {
            return 0x6A6A6A;
        }
        if (token(path, "quartz")) {
            return 0xE8E0D0;
        }
        if (token(path, "gold") || token(path, "golden")) {
            return 0xF2C94C;
        }
        if (token(path, "zinc")) {
            return 0xB8C8D8;
        }
        if (token(path, "aluminum") || token(path, "aluminium")) {
            return 0xD8DEE2;
        }
        if (token(path, "tungsten")) {
            return 0x8A9AA8;
        }
        if (token(path, "tin")) {
            return 0xC8C8C8;
        }
        if (token(path, "lead")) {
            return 0x8A8A8A;
        }
        if (token(path, "silver")) {
            return 0xE0E0E0;
        }
        if (token(path, "uranium")) {
            return 0xB8E04A;
        }
        return null;
    }

    private static boolean isMaterialBody(String path) {
        return path.matches("^(raw_iron|iron_(ingot|nugget|block|ore)|deepslate_iron_ore)$")
                || path.matches("^(raw_copper|copper_(ingot|block|ore)|deepslate_copper_ore"
                + "|(waxed_)?(exposed|weathered|oxidized)_copper(_block)?|(waxed_)?copper_block)$")
                || path.matches("^(raw_gold|gold_(ingot|nugget|block|ore)|deepslate_gold_ore)$")
                || path.matches("^(netherite_(ingot|scrap|block)|ancient_debris)$")
                || path.matches("^(diamond|diamond_(block|ore)|deepslate_diamond_ore)$")
                || path.matches("^(emerald|emerald_(block|ore)|deepslate_emerald_ore)$")
                || path.matches("^(redstone|redstone_(block|ore)|deepslate_redstone_ore)$")
                || path.matches("^(lapis_lazuli|lapis_(block|ore)|deepslate_lapis_ore)$")
                || path.matches("^(amethyst_shard|amethyst_block|budding_amethyst|amethyst_cluster"
                + "|(small|medium|large)_amethyst_bud)$")
                || path.matches("^(coal|coal_(block|ore)|deepslate_coal_ore)$")
                || path.matches("^(quartz|quartz_(block|pillar)|chiseled_quartz_block|smooth_quartz|nether_quartz_ore)$")
                || path.matches("^(raw_zinc|zinc_(ingot|nugget|block|ore)|deepslate_zinc_ore)$")
                || path.matches("^(raw_alumin(i)?um|alumin(i)?um_(ingot|nugget|block|ore)|deepslate_alumin(i)?um_ore)$")
                || path.matches("^(raw_tungsten|tungsten_(ingot|nugget|block|ore)|deepslate_tungsten_ore)$")
                || path.matches("^(raw_tin|tin_(ingot|nugget|block|ore)|deepslate_tin_ore)$")
                || path.matches("^(raw_lead|lead_(ingot|nugget|block|ore)|deepslate_lead_ore)$")
                || path.matches("^(raw_silver|silver_(ingot|nugget|block|ore)|deepslate_silver_ore)$")
                || path.matches("^(raw_uranium|uranium_(ingot|nugget|block|ore)|deepslate_uranium_ore)$");
    }

    private static boolean token(String path, String token) {
        return path.equals(token) || path.startsWith(token + "_") || path.endsWith("_" + token)
                || path.contains("_" + token + "_");
    }

    private record RarityInfo(String id, int color) {
    }

    private static final class ApotheosisRarity {
        private static Method getRarity;
        private static Method isMaterial;
        private static Method getMaterialRarity;
        private static boolean initialized;

        private static RarityInfo of(ItemStack stack) {
            if (!ModList.get().isLoaded("apotheosis")) {
                return null;
            }
            try {
                init();
                Object holder = getRarity.invoke(null, stack);
                if (!bound(holder) && isMaterial != null) {
                    if ((Boolean) isMaterial.invoke(null, stack.getItem())) {
                        holder = getMaterialRarity.invoke(null, stack.getItem());
                    }
                }
                return toInfo(holder);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                return null;
            }
        }

        private static void init() throws ReflectiveOperationException {
            if (initialized) {
                return;
            }
            Class<?> affixHelper = Class.forName("dev.shadowsoffire.apotheosis.affix.AffixHelper");
            getRarity = affixHelper.getMethod("getRarity", ItemStack.class);
            try {
                Class<?> registry = Class.forName("dev.shadowsoffire.apotheosis.loot.RarityRegistry");
                isMaterial = registry.getMethod("isMaterial", Item.class);
                getMaterialRarity = registry.getMethod("getMaterialRarity", Item.class);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                isMaterial = null;
                getMaterialRarity = null;
            }
            initialized = true;
        }

        private static boolean bound(Object holder) throws ReflectiveOperationException {
            return holder != null && (Boolean) holder.getClass().getMethod("isBound").invoke(holder);
        }

        private static RarityInfo toInfo(Object holder) throws ReflectiveOperationException {
            if (!bound(holder)) {
                return null;
            }
            Object id = holder.getClass().getMethod("getId").invoke(holder);
            Object rarity = holder.getClass().getMethod("get").invoke(holder);
            Object color = rarity.getClass().getMethod("color").invoke(rarity);
            int rgb = (Integer) color.getClass().getMethod("getValue").invoke(color);
            return new RarityInfo(String.valueOf(id), rgb);
        }
    }
}
