package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LootOverflowGameTests {
    private static final String[] TABLES = {
            "chests/end_city_treasure",
            "chests/buried_treasure",
            "chests/woodland_mansion",
            "chests/bastion_treasure"
    };
    private static final Class<?> GEM_ITEM = loadGemItem();

    @GameTest(template = "hopper_counter", batch = "loot_overflow", timeoutTicks = 400)
    public static void structureChestTablesRespectLimits(GameTestHelper test) {
        boolean previous = CarpetSettings.preventLootOverflow.value();
        CarpetSettings.preventLootOverflow.applyForSession(true);
        try {
            ServerLevel level = test.getLevel();
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
            level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());

            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.THIS_ENTITY, player)
                    .withParameter(LootContextParams.BLOCK_ENTITY, level.getBlockEntity(pos))
                    .withLuck(20.0F)
                    .create(LootContextParamSets.CHEST);

            for (String tableName : TABLES) {
                ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                        ResourceLocation.withDefaultNamespace(tableName));
                LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
                test.assertTrue(table != LootTable.EMPTY, "Missing loot table " + tableName);
                for (int seed = 0; seed < 40; seed++) {
                    SimpleContainer chest = new SimpleContainer(27);
                    table.fill(chest, params, 10_000L + seed);
                    assertLimits(test, tableName, chest, seed);
                }
            }
            test.succeed();
        } finally {
            CarpetSettings.preventLootOverflow.applyForSession(previous);
        }
    }

    private static void assertLimits(GameTestHelper test, String table, SimpleContainer chest, int seed) {
        int discs = 0;
        int books = 0;
        int gems = 0;
        int equipment = 0;
        Map<String, List<ItemStack>> namespaceGroups = new HashMap<>();

        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Item item = stack.getItem();
            if (stack.has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE)) {
                discs++;
            }
            if (stack.is(Items.ENCHANTED_BOOK)) {
                books++;
            }
            if (isGem(stack)) {
                gems++;
                continue;
            }
            ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals("minecraft")) {
                // The equipment cap covers vanilla gear. Modded knives count against their mod's slot limit.
                if (isEquipment(item)) equipment++;
                continue;
            }
            List<ItemStack> groups = namespaceGroups.computeIfAbsent(id.getNamespace(), key -> new ArrayList<>());
            if (stack.getMaxStackSize() > 1) {
                boolean merged = false;
                for (ItemStack representative : groups) {
                    if (ItemStack.isSameItemSameComponents(stack, representative)) {
                        merged = true;
                        break;
                    }
                }
                if (merged) {
                    continue;
                }
            }
            groups.add(stack);
        }

        String where = table + " seed=" + seed;
        test.assertTrue(discs <= 1, where + " discs=" + discs);
        test.assertTrue(books <= 2, where + " books=" + books);
        test.assertTrue(gems <= 3, where + " gems=" + gems);
        test.assertTrue(equipment <= 3, where + " equipment=" + equipment);
        for (Map.Entry<String, List<ItemStack>> entry : namespaceGroups.entrySet()) {
            int max = entry.getKey().equals("create") || entry.getKey().equals("farmersdelight") ? 4 : 3;
            test.assertTrue(entry.getValue().size() <= max,
                    where + " namespace=" + entry.getKey() + " slots=" + entry.getValue().size());
        }
    }

    private static boolean isEquipment(Item item) {
        return item instanceof TieredItem
                || item instanceof ArmorItem
                || item instanceof ShieldItem
                || item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof TridentItem;
    }

    private static Class<?> loadGemItem() {
        try {
            return Class.forName("dev.shadowsoffire.apotheosis.socket.gem.GemItem");
        } catch (ClassNotFoundException | LinkageError ignored) {
            return null;
        }
    }

    private static boolean isGem(ItemStack stack) {
        return GEM_ITEM != null && GEM_ITEM.isInstance(stack.getItem());
    }
}
