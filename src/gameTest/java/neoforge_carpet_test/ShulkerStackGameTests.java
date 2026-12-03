package neoforge_carpet_test;

import java.util.List;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShulkerStackGameTests {
    @GameTest(template = "hopper_counter", batch = "shulker_stacks")
    public static void stackOnlyEmptyShulkerBoxesInPhysicalSlots(GameTestHelper test) throws ReflectiveOperationException {
        var rule = CarpetSettings.stackableShulkerBoxes;
        test.assertTrue(rule.defaultValue.equals("false") && !rule.accepts("1") && !rule.accepts("65")
                && !rule.accepts("invalid"), "Invalid shulker stack limits were permitted");
        String previous = rule.value();
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withSuppressedOutput();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var empty = new ItemStack(Items.RED_SHULKER_BOX);
        var chest = new SimpleContainer(9);
        var menu = new ChestMenu(MenuType.GENERIC_9x1, 3, inventory, chest, 1);

        try {
            rule.apply("false");
            test.assertTrue(menu.getSlot(0).getMaxStackSize(empty) == 1, "Empty boxes stack before enabling the rule");
            server.getCommands().performPrefixedCommand(source, "carpet stackableShulkerBoxes 16");
            test.assertTrue(rule.value().equals("16") && menu.getSlot(0).getMaxStackSize(empty) == 16,
                    "The rule or its numeric value was not applied");

            chest.setItem(0, empty.copyWithCount(12));
            menu.setCarried(empty.copyWithCount(4));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            test.assertTrue(chest.getItem(0).getCount() == 16 && menu.getCarried().isEmpty(), "Chest pickup did not merge");

            chest.setItem(0, empty.copyWithCount(4));
            inventory.setItem(8, empty.copyWithCount(12));
            menu.quickMoveStack(player, 0);
            test.assertTrue(chest.getItem(0).isEmpty() && inventory.getItem(8).getCount() == 16,
                    "Shift transfer did not merge into the inventory");
            inventory.setItem(8, empty.copyWithCount(15));
            test.assertTrue(inventory.add(empty.copy()) && inventory.getItem(8).getCount() == 16,
                    "Inventory pickup did not merge with an existing box");

            inventory.clearContent();
            chest.setItem(1, empty.copyWithCount(2));
            chest.setItem(2, empty.copyWithCount(3));
            menu.setCarried(empty.copy());
            menu.clicked(3, 0, ClickType.PICKUP_ALL, player);
            test.assertTrue(menu.getCarried().getCount() == 6, "Double-click did not collect empty boxes");
            menu.setCarried(ItemStack.EMPTY);

            chest.setItem(0, empty.copyWithCount(13));
            test.assertTrue(HopperBlockEntity.addItem(null, chest, empty.copyWithCount(3), Direction.UP).isEmpty()
                    && chest.getItem(0).getCount() == 16, "The hopper did not fill the destination stack");
            var wrapper = new InvWrapper(chest);
            test.assertTrue(wrapper.insertItem(5, empty.copyWithCount(16), false).isEmpty(),
                    "The ordinary container capability rejected a stack of boxes");
            var handler = new ItemStackHandler(1);
            test.assertTrue(handler.insertItem(0, empty.copyWithCount(16), false).isEmpty()
                    && handler.extractItem(0, 16, true).getCount() == 16, "The modded item handler did not stack boxes");

            var filled = empty.copy();
            filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE))));
            var unopened = empty.copy();
            unopened.set(DataComponents.CONTAINER_LOOT, new SeededContainerLoot(ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.withDefaultNamespace("chests/simple_dungeon")), 0));
            test.assertTrue(menu.getSlot(0).getMaxStackSize(filled) == 1
                    && menu.getSlot(0).getMaxStackSize(unopened) == 1, "A box containing items or loot became stackable");

            BlockPos cauldron = test.absolutePos(new BlockPos(5, 1, 1));
            level.setBlockAndUpdate(cauldron, Blocks.WATER_CAULDRON.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, empty.copyWithCount(3));
            CauldronInteraction.WATER.map().get(Items.RED_SHULKER_BOX).interact(level.getBlockState(cauldron),
                    level, cauldron, player, InteractionHand.MAIN_HAND, player.getMainHandItem());
            test.assertTrue(player.getMainHandItem().is(Items.RED_SHULKER_BOX) && player.getMainHandItem().getCount() == 2
                    && inventory.countItem(Items.SHULKER_BOX) == 1, "Washing a stack did not clean exactly one box");

            rule.apply("true");
            test.assertTrue(menu.getSlot(0).getMaxStackSize(empty) == 64 && !empty.isStackable(),
                    "The 64 limit was missing or changed global item stacking");
            var saved = empty.copyWithCount(64).save(level.registryAccess());
            test.assertTrue(ItemStack.parse(level.registryAccess(), saved).orElseThrow().getCount() == 64,
                    "The inventory stack did not survive serialization");
            if (ModList.get().isLoaded("ae2")) {
                Class<?> itemKey = Class.forName("appeng.api.stacks.AEItemKey");
                Object key = itemKey.getMethod("of", ItemStack.class).invoke(null, empty);
                test.assertTrue(((Integer) itemKey.getMethod("getMaxStackSize").invoke(key)) == 1,
                        "AE2 digital storage inherited the physical stack size");
            }
            rule.apply("false");
            test.assertTrue(handler.getStackInSlot(0).getCount() == 16
                    && handler.insertItem(0, empty.copy(), false).getCount() == 1,
                    "Disabling the rule changed existing stacks or allowed them to grow");
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }
}
