package neoforge_carpet_test;

import static neoforge_carpet_test.MovableBlockEntitiesGameTests.assertStack;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.carpetAllows;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.container;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.extend;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.pushable;

import java.util.ArrayList;
import java.util.List;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class PistonContainerCompatGameTests {
    @GameTest(template = "hopper_counter", batch = "piston_dispense")
    public static void movedDispenserAndDropperStillOperate(GameTestHelper test) {
        var rule = CarpetSettings.movableBlockEntities;
        boolean previous = rule.value();
        BlockPos dispenserPiston = piston(0);
        BlockPos dropperPiston = piston(1);
        BlockPos dispenser = dispenserPiston.east(2);
        BlockPos dropper = dropperPiston.east(2);

        step(previous, () -> {
            rule.apply(true);
            placePiston(test, dispenserPiston, false);
            placePiston(test, dropperPiston, false);
            test.setBlock(dispenser.west(), Blocks.DISPENSER.defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.UP));
            test.setBlock(dropper.west(), Blocks.DROPPER.defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.UP));
            container(test, dispenser.west()).setItem(0, new ItemStack(Items.ARROW, 7));
            container(test, dropper.west()).setItem(0, new ItemStack(Items.GOLD_INGOT, 9));
            extend(test, dispenserPiston);
            extend(test, dropperPiston);
        });

        test.startSequence().thenExecuteAfter(5, () -> step(previous, () -> {
            test.assertBlockPresent(Blocks.DISPENSER, dispenser);
            test.assertBlockPresent(Blocks.DROPPER, dropper);
            assertStack(test, dispenser, 0, Items.ARROW, 7);
            assertStack(test, dropper, 0, Items.GOLD_INGOT, 9);
            test.assertTrue(test.getBlockState(dispenser).getValue(BlockStateProperties.FACING) == Direction.UP
                    && test.getBlockState(dropper).getValue(BlockStateProperties.FACING) == Direction.UP,
                    "Piston changed the dispensing direction");
            test.setBlock(dispenser.north(), Blocks.REDSTONE_BLOCK);
            test.setBlock(dropper.north(), Blocks.REDSTONE_BLOCK);
        })).thenExecuteAfter(5, () -> {
            try {
                assertStack(test, dispenser, 0, Items.ARROW, 6);
                assertStack(test, dropper, 0, Items.GOLD_INGOT, 8);
                test.assertTrue(test.getEntities(EntityType.ARROW, dispenser, 6).size() == 1,
                        "Moved dispenser did not fire one arrow");
                test.assertTrue(countDrops(test, dropper, Items.GOLD_INGOT) == 1,
                        "Moved dropper did not emit one item");
            } finally {
                rule.apply(previous);
            }
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "piston_vault")
    public static void createVaultMovesEachInventoryAndReforms(GameTestHelper test) {
        Block vault = block("create:item_vault");
        if (vault == null) {
            test.succeed();
            return;
        }

        var rule = CarpetSettings.movableBlockEntities;
        boolean previous = rule.value();
        BlockPos piston = piston(0);
        BlockPos first = piston.east();
        BlockPos second = first.east();
        BlockPos interrupted = piston(3);
        BlockState state = vault.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X);

        step(previous, () -> {
            rule.apply(false);
            placePiston(test, piston, true);
            placePiston(test, interrupted, false);
            test.setBlock(first, state);
            test.setBlock(second, state);
            test.setBlock(interrupted.east(), state);
            test.assertTrue(!carpetAllows(test, first, vault), "Carpet allowed a vault with the rule off");
        });

        test.startSequence().thenExecuteAfter(4, () -> step(previous, () -> {
            IItemHandler whole = inventory(test, first);
            IItemHandler single = inventory(test, interrupted.east());
            int partSlots = single.getSlots();
            test.assertTrue(whole.getSlots() == 2 * partSlots, "Create did not form the original two-part vault");
            putInSlot(test, whole, 0, Items.DIAMOND, 11);
            putInSlot(test, whole, partSlots, Items.GOLD_INGOT, 19);
            putInSlot(test, single, 0, Items.EMERALD, 23);
            rule.apply(true);
            extend(test, piston);
            extend(test, interrupted);
            test.getLevel().destroyBlock(test.absolutePos(interrupted.east(2)), true);
            test.assertTrue(countDrops(test, interrupted.east(2), Items.EMERALD) == 23,
                    "Broken moving vault lost or duplicated its inventory");
        })).thenExecuteAfter(8, () -> step(previous, () -> {
            test.assertBlockPresent(vault, second);
            test.assertBlockPresent(vault, second.east());
            IItemHandler whole = inventory(test, second);
            int partSlots = whole.getSlots() / 2;
            test.assertTrue(inventory(test, second.east()).getSlots() == whole.getSlots(),
                    "Destination vault does not share access across both parts");
            assertItem(test, whole.getStackInSlot(0), Items.DIAMOND, 11);
            assertItem(test, whole.getStackInSlot(partSlots), Items.GOLD_INGOT, 19);
            test.setBlock(piston.west(), Blocks.AIR);
        })).thenExecuteAfter(8, () -> {
            try {
                test.assertBlockPresent(vault, first);
                test.assertBlockPresent(Blocks.AIR, second);
                test.assertBlockPresent(vault, second.east());
                IItemHandler pulled = inventory(test, first);
                IItemHandler stays = inventory(test, second.east());
                test.assertTrue(pulled.getSlots() == stays.getSlots(), "Pulled vault did not separate from old controller");
                assertItem(test, pulled.getStackInSlot(0), Items.DIAMOND, 11);
                assertItem(test, stays.getStackInSlot(0), Items.GOLD_INGOT, 19);
            } finally {
                rule.apply(previous);
            }
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "piston_variant_chests")
    public static void pistonCarriesBarrelsAndVariantChests(GameTestHelper test) {
        List<Block> containers = new ArrayList<>();
        containers.add(Blocks.BARREL);
        for (String id : List.of("twilightforest:canopy_chest", "twilightforest:mangrove_trapped_chest",
                "ae2:sky_stone_chest", "ae2:smooth_sky_stone_chest")) {
            Block block = block(id);
            if (block != null) {
                containers.add(block);
            }
        }

        var rule = CarpetSettings.movableBlockEntities;
        boolean previous = rule.value();
        step(previous, () -> {
            rule.apply(true);
            for (int i = 0; i < containers.size(); i++) {
                BlockPos piston = piston(i);
                placePiston(test, piston, false);
                test.setBlock(piston.east(), containers.get(i));
                putInSlot(test, inventory(test, piston.east()), 0, Items.GOLD_INGOT, 10 + i);
                extend(test, piston);
            }
        });
        test.startSequence().thenExecuteAfter(6, () -> {
            try {
                for (int i = 0; i < containers.size(); i++) {
                    BlockPos destination = piston(i).east(2);
                    test.assertBlockPresent(containers.get(i), destination);
                    assertItem(test, inventory(test, destination).getStackInSlot(0), Items.GOLD_INGOT, 10 + i);
                }
                test.assertTrue(test.getEntities(EntityType.ITEM).isEmpty(), "Moving a variant chest spilled its inventory");
            } finally {
                rule.apply(previous);
            }
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "piston_supplementaries")
    public static void supplementariesContainersRetainItemsAndNativePistonReactions(GameTestHelper test) {
        Block lunch = block("supplementaries:lunch_basket");
        if (lunch == null) {
            test.succeed();
            return;
        }
        Block shelf = block("supplementaries:item_shelf");
        Block pedestal = block("supplementaries:pedestal");
        Block safe = block("supplementaries:safe");
        Block sack = block("supplementaries:sack");
        Block cage = block("supplementaries:cage");
        Block jar = block("supplementaries:jar");

        var rule = CarpetSettings.movableBlockEntities;
        boolean previous = rule.value();
        step(previous, () -> {
            rule.apply(true);
            test.assertTrue(!pushable(test, piston(0), safe), "Supplementaries safe lost its piston protection");
            for (Block block : List.of(sack, cage, jar)) {
                test.assertTrue(block.defaultBlockState().getPistonPushReaction() == PushReaction.DESTROY
                        && !pushable(test, piston(0), block),
                        "Supplementaries block lost its packed-drop reaction: " + block);
            }

            BlockPos lunchStart = piston(0).east();
            BlockPos shelfStart = piston(1).east();
            BlockPos pedestalStart = piston(2).east();
            for (int i = 0; i < 3; i++) {
                placePiston(test, piston(i), false);
                test.setBlock(piston(i).east().below(), Blocks.STONE);
                test.setBlock(piston(i).east(2).below(), Blocks.STONE);
            }
            test.setBlock(shelfStart.south(), Blocks.STONE);
            test.setBlock(shelfStart.east().south(), Blocks.STONE);
            test.setBlock(lunchStart, lunch);
            test.setBlock(shelfStart, shelf.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
            test.setBlock(pedestalStart, pedestal);

            container(test, lunchStart).setItem(0, new ItemStack(Items.COOKED_BEEF, 4));
            container(test, shelfStart).setItem(0, new ItemStack(Items.EMERALD));
            container(test, pedestalStart).setItem(0, new ItemStack(Items.DIAMOND));
            for (int i = 0; i < 3; i++) {
                extend(test, piston(i));
            }
        });

        test.startSequence().thenExecuteAfter(6, () -> {
            try {
                test.assertBlockPresent(lunch, piston(0).east(2));
                test.assertBlockPresent(shelf, piston(1).east(2));
                test.assertBlockPresent(pedestal, piston(2).east(2));
                assertStack(test, piston(0).east(2), 0, Items.COOKED_BEEF, 4);
                assertStack(test, piston(1).east(2), 0, Items.EMERALD, 1);
                assertStack(test, piston(2).east(2), 0, Items.DIAMOND, 1);
                test.assertTrue(test.getEntities(EntityType.ITEM).isEmpty(), "Moving a Supplementaries container spilled items");
            } finally {
                rule.apply(previous);
            }
        }).thenSucceed();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
    }

    private static BlockPos piston(int i) {
        return new BlockPos(1 + i * 4, 2, 1);
    }

    static void placePiston(GameTestHelper test, BlockPos pos, boolean sticky) {
        Block block = sticky ? Blocks.STICKY_PISTON : Blocks.PISTON;
        test.setBlock(pos, block.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
    }

    private static IItemHandler inventory(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        BlockPos absolute = test.absolutePos(pos);
        if (level.getBlockEntity(absolute) instanceof Container container) {
            return new net.neoforged.neoforge.items.wrapper.InvWrapper(container);
        }
        IItemHandler inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, absolute, null);
        test.assertTrue(inventory != null, "No item handler at " + pos);
        return inventory;
    }

    private static void putInSlot(GameTestHelper test, IItemHandler handler, int slot, Item item, int count) {
        test.assertTrue(handler.insertItem(slot, new ItemStack(item, count), false).isEmpty(),
                "Could not fill slot " + slot);
    }

    private static void assertItem(GameTestHelper test, ItemStack stack, Item item, int count) {
        test.assertTrue(stack.is(item) && stack.getCount() == count, "Unexpected moved inventory stack " + stack);
    }

    private static int countDrops(GameTestHelper test, BlockPos pos, Item item) {
        return test.getEntities(EntityType.ITEM, pos, 2).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void step(boolean previous, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | Error failure) {
            CarpetSettings.movableBlockEntities.apply(previous);
            throw failure;
        }
    }
}
