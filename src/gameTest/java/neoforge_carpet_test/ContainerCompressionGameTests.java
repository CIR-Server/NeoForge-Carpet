package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ContainerCompressionGameTests {
    @GameTest(template = "hopper_counter")
    public static void compressedItemsStayInPhysicalSlots(GameTestHelper test) throws ReflectiveOperationException {
        verify(test, Items.EGG, CarpetSettings.compressedEggs);
        verify(test, Items.ENDER_PEARL, CarpetSettings.compressedPearl);
        verify(test, Items.BUCKET, CarpetSettings.compressedBucket);
        test.succeed();
    }

    private static void verify(GameTestHelper test, Item item, Setting<Boolean> rule) throws ReflectiveOperationException {
        var server = test.getLevel().getServer();
        test.assertTrue(server.getCommands().getDispatcher().getRoot().getChild("carpet").getChild(rule.name) != null,
                "Missing /carpet " + rule.name);
        test.assertTrue(!rule.defaultValue, rule.name + " starts enabled");
        boolean previous = rule.value();
        ItemStack physical = new ItemStack(item);
        int standard = physical.getMaxStackSize();

        try {
            rule.apply(false);
            SimpleContainer storage = new SimpleContainer(9);
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            var menu = new ChestMenu(MenuType.GENERIC_9x1, 13, player.getInventory(), storage, 1);
            test.assertTrue(menu.getSlot(0).getMaxStackSize(physical) == standard, "Default slot limit changed");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "carpet " + rule.name + " true");
            test.assertTrue(rule.value(), "Rule command did not enable " + rule.name);

            storage.setItem(0, physical.copyWithCount(16));
            menu.setCarried(physical.copyWithCount(48));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            test.assertTrue(storage.getItem(0).getCount() == 64 && menu.getCarried().isEmpty(), "Normal chest click did not merge to 64");

            menu.setCarried(physical.copyWithCount(32));
            menu.clicked(-999, 0, ClickType.QUICK_CRAFT, player);
            menu.clicked(1, 1, ClickType.QUICK_CRAFT, player);
            menu.clicked(2, 1, ClickType.QUICK_CRAFT, player);
            menu.clicked(-999, 2, ClickType.QUICK_CRAFT, player);
            test.assertTrue(storage.getItem(1).getCount() == 16 && storage.getItem(2).getCount() == 16
                    && menu.getCarried().isEmpty(), "Chest quick-craft did not distribute the items");

            player.getInventory().setItem(0, physical.copyWithCount(16));
            test.assertTrue(player.getInventory().add(physical.copyWithCount(48))
                    && player.getInventory().getItem(0).getCount() == 64, "Player inventory did not merge to 64");
            player.getInventory().setItem(0, ItemStack.EMPTY);
            menu.quickMoveStack(player, 0);
            test.assertTrue(storage.getItem(0).isEmpty() && player.getInventory().getItem(8).getCount() == 64,
                    "Shift transfer did not preserve the compressed stack");

            InvWrapper wrapped = new InvWrapper(storage);
            test.assertTrue(wrapped.insertItem(3, physical.copyWithCount(64), false).isEmpty()
                    && storage.getItem(3).getCount() == 64, "Vanilla item capability did not accept 64");
            test.assertTrue(wrapped.insertItem(3, physical.copyWithCount(1), false).getCount() == 1,
                    "Full vanilla item capability accepted an extra item");
            SidedInvWrapper sided = new SidedInvWrapper(new SidedTestContainer(), Direction.UP);
            test.assertTrue(sided.insertItem(0, physical.copyWithCount(48), false).isEmpty()
                    && sided.insertItem(0, physical.copyWithCount(16), false).isEmpty()
                    && sided.getStackInSlot(0).getCount() == 64, "Sided inventory did not merge to 64");

            ItemStackHandler handler = new ItemStackHandler(1);
            SlotItemHandler slot = new SlotItemHandler(handler, 0, 0, 0);
            test.assertTrue(slot.getMaxStackSize(physical) == 64
                    && handler.insertItem(0, physical.copyWithCount(64), false).isEmpty(), "Mod item handler did not accept 64");
            test.assertTrue(handler.extractItem(0, 64, true).getCount() == 64
                    && handler.getStackInSlot(0).getCount() == 64, "Simulated extraction changed the mod inventory");
            test.assertTrue(physical.getMaxStackSize() == standard, "The rule changed the global item limit");
            test.assertTrue(new ItemStack(Items.WATER_BUCKET).getMaxStackSize() == 1
                    && slot.getMaxStackSize(new ItemStack(Items.WATER_BUCKET)) == 1, "A filled bucket gained compression");
            if (ModList.get().isLoaded("ae2")) {
                Class<?> key = Class.forName("appeng.api.stacks.AEItemKey");
                Object networkKey = key.getMethod("of", ItemStack.class).invoke(null, physical);
                test.assertTrue(((Integer) key.getMethod("getMaxStackSize").invoke(networkKey)) == standard,
                        "AE2 inherited the physical slot stack limit");
            }

            rule.apply(false);
            test.assertTrue(slot.getMaxStackSize(physical) == standard && handler.getStackInSlot(0).getCount() == 64
                    && handler.insertItem(0, physical.copyWithCount(1), false).getCount() == 1,
                    "Changing the rule discarded an existing stack or allowed it to grow");
        } finally {
            rule.apply(previous);
        }
    }

    private static final class SidedTestContainer extends SimpleContainer implements WorldlyContainer {
        private SidedTestContainer() {
            super(1);
        }

        @Override
        public int[] getSlotsForFace(Direction side) {
            return new int[]{0};
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
            return true;
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return true;
        }
    }
}
