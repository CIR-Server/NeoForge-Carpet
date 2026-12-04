package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

import java.util.List;
import java.util.function.Predicate;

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

    @GameTest(template = "hopper_counter", batch = "compressed_creative")
    public static void creativeCompressionConservesStacks(GameTestHelper test) {
        var player = ShulkerStackGameTests.creativePlayer(test, "CompressionTest");
        verifyCreative(test, player, Items.EGG, CarpetSettings.compressedEggs);
        verifyCreative(test, player, Items.ENDER_PEARL, CarpetSettings.compressedPearl);
        verifyCreative(test, player, Items.BUCKET, CarpetSettings.compressedBucket);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "compressed_create_depot")
    public static void createDepotReceivesWholeCompressedItems(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) {
            verifyDepot(test, Items.EGG, CarpetSettings.compressedEggs);
            verifyDepot(test, Items.ENDER_PEARL, CarpetSettings.compressedPearl);
            verifyDepot(test, Items.BUCKET, CarpetSettings.compressedBucket);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "compressed_create_vault")
    public static void createExtractionUsesTheVaultStackLimit(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        BlockPos position = test.absolutePos(new BlockPos(3, 2, 2));
        var vault = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "item_vault"));
        level.setBlockAndUpdate(position, vault.defaultBlockState());
        var blockEntity = level.getBlockEntity(position);
        blockEntity.getClass().getMethod("initialize").invoke(blockEntity);
        IItemHandler inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, position, Direction.EAST);
        test.assertTrue(inventory != null && inventory.getSlots() >= 2, "Missing the Create vault's item capability");

        var helper = Class.forName("com.simibubi.create.foundation.item.ItemHelper");
        var mode = Class.forName(helper.getName() + "$ExtractionCountMode");
        var extract = helper.getMethod("extract", IItemHandler.class, Predicate.class, mode, int.class, boolean.class);
        Object exactly = mode.getField("EXACTLY").get(null);
        Object upTo = mode.getField("UPTO").get(null);
        String boxes = CarpetSettings.stackableShulkerBoxes.value();
        boolean eggs = CarpetSettings.compressedEggs.value();
        boolean buckets = CarpetSettings.compressedBucket.value();
        boolean pearls = CarpetSettings.compressedPearl.value();
        try {
            CarpetSettings.stackableShulkerBoxes.applyForSession("true");
            CarpetSettings.compressedEggs.applyForSession(true);
            CarpetSettings.compressedBucket.applyForSession(true);
            CarpetSettings.compressedPearl.applyForSession(true);
            for (Item item : List.of(Items.MAGENTA_SHULKER_BOX, Items.EGG, Items.BUCKET, Items.ENDER_PEARL)) {
                test.assertTrue(inventory.insertItem(0, new ItemStack(item, 32), false).isEmpty()
                                && inventory.insertItem(1, new ItemStack(item, 32), false).isEmpty(),
                        "The vault did not accept two 32-item stacks");
                Predicate<ItemStack> selected = stack -> stack.is(item);
                var preview = (ItemStack) extract.invoke(null, inventory, selected, exactly, 64, true);
                test.assertTrue(preview.getCount() == 64 && inventory.getStackInSlot(0).getCount() == 32
                                && inventory.getStackInSlot(1).getCount() == 32,
                        "A funnel simulation could not see the full vault stack or changed storage");
                var first = (ItemStack) extract.invoke(null, inventory, selected, exactly, 32, false);
                var rest = (ItemStack) extract.invoke(null, inventory, selected, upTo, 64, false);
                test.assertTrue(first.getCount() == 32 && rest.getCount() == 32
                                && inventory.getStackInSlot(0).isEmpty() && inventory.getStackInSlot(1).isEmpty(),
                        "Exact funnel and up-to chute extraction lost items or left them in the vault");
            }
        } finally {
            CarpetSettings.stackableShulkerBoxes.applyForSession(boxes);
            CarpetSettings.compressedEggs.applyForSession(eggs);
            CarpetSettings.compressedBucket.applyForSession(buckets);
            CarpetSettings.compressedPearl.applyForSession(pearls);
            level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
        }
        test.succeed();
    }

    private static void verifyCreative(GameTestHelper test, ServerPlayer player, Item item, Setting<Boolean> rule) {
        boolean previous = rule.value();
        int slot = InventoryMenu.USE_ROW_SLOT_START;
        var inventory = player.getInventory();
        ItemStack stack = new ItemStack(item, 64);
        try {
            rule.applyForSession(true);
            ShulkerStackGameTests.sendCreativeSlot(test, player, slot, stack);
            test.assertTrue(inventory.getItem(0).getCount() == 64,
                    "Creative slot packet dropped " + rule.name + " from 64 to " + inventory.getItem(0).getCount());
            ShulkerStackGameTests.sendCreativeSlot(test, player, slot, stack.copyWithCount(65));
            test.assertTrue(inventory.getItem(0).getCount() == 64, "Creative slot packet accepted over 64");

            ItemEntity single = ShulkerStackGameTests.throwFromCreativeSlot(test, player, slot, 0, item, 1);
            test.assertTrue(inventory.getItem(0).getCount() == 63, "Single throw did not leave 63 in the source slot");
            single.setNoPickUpDelay();
            single.playerTouch(player);
            test.assertTrue(single.isRemoved() && inventory.getItem(0).getCount() == 64,
                    "Picking up a single item did not restore the stack to 64");

            rule.applyForSession(false);
            ItemEntity whole = ShulkerStackGameTests.throwFromCreativeSlot(test, player, slot, 1, item, 64);
            test.assertTrue(inventory.getItem(0).isEmpty(), "Whole stack throw left items in the source slot");
            whole.setNoPickUpDelay();
            whole.playerTouch(player);
            test.assertTrue(whole.isRemoved() && inventory.countItem(item) == 64,
                    "Picking up a stack after disabling its rule lost items");
            inventory.clearContent();
            ShulkerStackGameTests.sendCreativeSlot(test, player, slot, stack);
            test.assertTrue(inventory.getItem(0).isEmpty(), "Creative slot accepted 64 with its rule disabled");

            rule.applyForSession(true);
            ShulkerStackGameTests.sendCreativeSlot(test, player, -1, stack);
            var cursorDrop = player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                    drop -> drop.getItem().is(item));
            test.assertTrue(cursorDrop.size() == 1 && cursorDrop.getFirst().getItem().getCount() == 64,
                    "Creative cursor throw did not put an intact stack of 64 on the ground");
            cursorDrop.forEach(ItemEntity::discard);
        } finally {
            inventory.clearContent();
            rule.applyForSession(previous);
        }
    }

    private static void verifyDepot(GameTestHelper test, Item item, Setting<Boolean> rule) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 2, 2));
        var depot = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "depot"));
        boolean previous = rule.value();
        try {
            level.setBlockAndUpdate(pos, depot.defaultBlockState());
            var storage = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            test.assertTrue(storage != null, "Create depot did not expose its item handler");
            var stack = new ItemStack(item, 64);
            int standard = stack.getMaxStackSize();

            rule.applyForSession(false);
            var ordinaryDrop = dropOntoDepot(test, pos, stack.copy());
            test.assertTrue(storage.getStackInSlot(0).getCount() == standard
                            && ordinaryDrop.getItem().getCount() == 64 - standard,
                    "Disabled compression did not leave the ordinary depot limit and remainder");
            ordinaryDrop.discard();
            storage.extractItem(0, 64, false);

            rule.applyForSession(true);
            test.assertTrue(storage.insertItem(0, stack.copy(), true).isEmpty() && storage.getStackInSlot(0).isEmpty(),
                    "Simulated depot insertion used the ordinary limit for " + item);
            var compressedDrop = dropOntoDepot(test, pos, stack.copy());
            test.assertTrue(compressedDrop.isRemoved() && storage.getStackInSlot(0).getCount() == 64,
                    "A Create depot stored " + storage.getStackInSlot(0).getCount()
                            + " and left " + compressedDrop.getItem().getCount() + " of 64 " + item);
            test.assertTrue(storage.getSlotLimit(0) == 64 && storage.extractItem(0, 64, false).getCount() == 64,
                    "The depot advertised or extracted a different count than it stored");
        } finally {
            rule.applyForSession(previous);
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static ItemEntity dropOntoDepot(GameTestHelper test, BlockPos pos, ItemStack stack) {
        var level = test.getLevel();
        Vec3 position = Vec3.atBottomCenterOf(pos).add(0, .9, 0);
        ItemEntity drop = new ItemEntity(level, position.x, position.y, position.z, stack);
        level.addFreshEntity(drop);
        level.getBlockState(pos).getBlock().updateEntityAfterFallOn(level, drop);
        return drop;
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
