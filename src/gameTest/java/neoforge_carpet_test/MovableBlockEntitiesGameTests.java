package neoforge_carpet_test;

import neoforge_carpet.rules.piston.PistonBlockEntities;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class MovableBlockEntitiesGameTests {
    @GameTest(template = "hopper_counter")
    public static void pistonsCarryInventoriesThroughExtensionRetractionAndReload(GameTestHelper test) {
        var rule = CarpetSettings.movableBlockEntities;
        boolean previous = rule.value();
        BlockPos piston = new BlockPos(1, 2, 1);
        BlockPos chest = piston.east();
        BlockPos hopper = piston.east(2);
        var level = test.getLevel();

        try {
            rule.apply(false);
            test.assertTrue(!carpetAllows(test, chest, Blocks.CHEST), "Rule-off Carpet allowed a chest");
            rule.apply(true);
            test.assertTrue(!carpetAllows(test, chest, Blocks.ENDER_CHEST), "Carpet allowed an ender chest");
            test.assertTrue(!carpetAllows(test, chest, Blocks.SPAWNER), "Carpet allowed a spawner");
            checkModBlock(test, chest, "ae2:chest");
            checkModBlock(test, chest, "ae2:controller");

            test.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            test.setBlock(chest, Blocks.CHEST);
            test.setBlock(hopper, Blocks.HOPPER);
            ChestBlockEntity original = (ChestBlockEntity) level.getBlockEntity(test.absolutePos(chest));
            ItemStack namedChest = new ItemStack(Items.CHEST);
            namedChest.set(DataComponents.CUSTOM_NAME, Component.literal("Moving chest"));
            original.applyComponentsFromItemStack(namedChest);
            original.setItem(5, new ItemStack(Items.DIAMOND, 17));
            container(test, hopper).setItem(0, new ItemStack(Items.STONE, 3));
            extend(test, piston);

            BlockPos destination = test.absolutePos(chest.east());
            var mover = (PistonMovingBlockEntity) level.getBlockEntity(destination);
            var saved = mover.saveWithoutMetadata(level.registryAccess());
            test.assertTrue(saved.contains(PistonBlockEntities.CARRIED_DATA), "Moving chest data was not saved");
            test.assertTrue(!mover.getUpdateTag(level.registryAccess()).contains(PistonBlockEntities.CARRIED_DATA),
                    "Moving chest inventory is in the client update tag");
            test.assertTrue(original.isRemoved() && level.getBlockEntity(test.absolutePos(chest)) != original,
                    "Original chest was not detached");
            rule.apply(false);
            var reloaded = new PistonMovingBlockEntity(destination, level.getBlockState(destination));
            reloaded.loadWithComponents(saved, level.registryAccess());
            level.removeBlockEntity(destination);
            level.setBlockEntity(reloaded);
        } catch (RuntimeException | Error failure) {
            rule.apply(previous);
            throw failure;
        }

        test.startSequence().thenExecuteAfter(5, () -> {
            try {
                test.assertBlockPresent(Blocks.CHEST, chest.east());
                test.assertBlockPresent(Blocks.HOPPER, hopper.east());
                assertStack(test, chest.east(), 5, Items.DIAMOND, 17);
                assertStack(test, hopper.east(), 0, Items.STONE, 3);
                var movedChest = (ChestBlockEntity) level.getBlockEntity(test.absolutePos(chest.east()));
                test.assertTrue(movedChest.getName().getString().equals("Moving chest"), "Custom name was lost");
                test.assertTrue(test.getEntities(EntityType.ITEM).isEmpty(), "Moving containers spilled items");

                rule.apply(true);
                test.setBlock(piston.west(), Blocks.AIR);
            } catch (RuntimeException | Error failure) {
                rule.apply(previous);
                throw failure;
            }
        }).thenExecuteAfter(5, () -> {
            try {
                test.assertBlockPresent(Blocks.CHEST, chest);
                assertStack(test, chest, 5, Items.DIAMOND, 17);
                assertStack(test, hopper.east(), 0, Items.STONE, 3);
                test.assertTrue(test.getEntities(EntityType.ITEM).isEmpty(), "Retracting the chest spilled items");
            } finally {
                rule.apply(previous);
            }
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter")
    public static void interruptedPistonsDropContainerContentsExactlyOnce(GameTestHelper test) {
        var rule = CarpetSettings.movableBlockEntities;
        boolean previous = rule.value();
        // This case is synchronous so it cannot reset the first test's rule while its piston is in flight.
        try {
            rule.apply(true);
            BlockPos chestPiston = new BlockPos(1, 2, 1);
            BlockPos shulkerPiston = new BlockPos(9, 2, 1);
            test.setBlock(chestPiston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            test.setBlock(shulkerPiston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            test.setBlock(chestPiston.east(), Blocks.CHEST);
            test.setBlock(shulkerPiston.east(), Blocks.SHULKER_BOX);
            container(test, chestPiston.east()).setItem(0, new ItemStack(Items.EMERALD, 23));
            container(test, shulkerPiston.east()).setItem(0, new ItemStack(Items.GOLD_INGOT, 19));
            extend(test, chestPiston);
            test.assertBlockPresent(Blocks.MOVING_PISTON, chestPiston.east(2));
            extend(test, shulkerPiston);
            test.assertBlockPresent(Blocks.AIR, shulkerPiston.east(2));
            rule.apply(false);
            test.getLevel().destroyBlock(test.absolutePos(chestPiston.east(2)), true);

            var drops = test.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).toList();
            test.assertTrue(drops.stream().filter(s -> s.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum() == 23,
                    "Interrupted chest duplicated or lost its items");
            test.assertTrue(drops.stream().noneMatch(s -> s.is(Items.GOLD_INGOT)), "Shulker contents spilled separately");
            var shulkers = drops.stream().filter(s -> s.is(Items.SHULKER_BOX)).toList();
            test.assertTrue(shulkers.size() == 1 && shulkers.getFirst().getCount() == 1,
                    "A shulker broken by the piston must drop exactly one box");
            int gold = shulkers.getFirst().getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .nonEmptyStream().filter(s -> s.is(Items.GOLD_INGOT)).mapToInt(ItemStack::getCount).sum();
            test.assertTrue(gold == 19, "Shulker broken by the piston lost its contained stack");
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }

    static void extend(GameTestHelper test, BlockPos relative) {
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(relative);
        level.setBlock(pos.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        test.assertTrue(level.getBlockState(pos).triggerEvent(level, pos, 0, Direction.EAST.get3DDataValue()),
                "Piston failed to extend at " + relative);
    }

    static boolean pushable(GameTestHelper test, BlockPos pos, Block block) {
        return PistonBaseBlock.isPushable(block.defaultBlockState(), test.getLevel(), test.absolutePos(pos),
                Direction.EAST, false, Direction.EAST);
    }

    static boolean carpetAllows(GameTestHelper test, BlockPos pos, Block block) {
        return PistonBlockEntities.allowsMovement(test.getLevel(), test.absolutePos(pos), Direction.EAST,
                block.defaultBlockState());
    }

    private static void checkModBlock(GameTestHelper test, BlockPos pos, String key) {
        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(key)).ifPresent(block ->
                test.assertTrue(!carpetAllows(test, pos, block), "Carpet accepted a protected mod block " + key));
    }

    static Container container(GameTestHelper test, BlockPos pos) {
        BlockEntity entity = test.getLevel().getBlockEntity(test.absolutePos(pos));
        test.assertTrue(entity instanceof Container, "No container at " + pos);
        return (Container) entity;
    }

    static void assertStack(GameTestHelper test, BlockPos pos, int slot, net.minecraft.world.item.Item item, int count) {
        ItemStack stack = container(test, pos).getItem(slot);
        test.assertTrue(stack.is(item) && stack.getCount() == count, "Incorrect carried stack at " + pos + ": " + stack);
    }
}
