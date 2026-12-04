package neoforge_carpet_test;

import static neoforge_carpet_test.MovableBlockEntitiesGameTests.assertStack;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.carpetAllows;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.container;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.extend;
import static neoforge_carpet_test.MovableBlockEntitiesGameTests.pushable;
import static neoforge_carpet_test.PistonContainerCompatGameTests.placePiston;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class MovableShulkerBoxGameTests {
    @GameTest(template = "hopper_counter", batch = "piston_shulker")
    public static void shulkersMoveWithoutTheGeneralRule(GameTestHelper test) {
        var general = CarpetSettings.movableBlockEntities;
        var shulker = CarpetSettings.movableShulkerBox;
        boolean oldGeneral = general.value();
        boolean oldShulker = shulker.value();
        BlockPos piston = new BlockPos(1, 2, 1);
        BlockPos interrupted = new BlockPos(9, 2, 1);

        try {
            general.apply(true);
            shulker.apply(false);
            test.assertTrue(!pushable(test, piston.east(), Blocks.SHULKER_BOX),
                    "General movable block entities rule changed the shulker's break reaction");
            general.apply(false);
            shulker.apply(true);
            test.assertTrue(!carpetAllows(test, piston.east(), Blocks.CHEST), "Shulker rule allowed ordinary chest movement");

            placePiston(test, piston, true);
            placePiston(test, interrupted, false);
            test.setBlock(piston.east(), Blocks.BLUE_SHULKER_BOX);
            test.setBlock(piston.east(2), Blocks.RED_SHULKER_BOX);
            test.setBlock(interrupted.east(), Blocks.SHULKER_BOX);
            container(test, piston.east()).setItem(2, new ItemStack(Items.GOLD_INGOT, 13));
            container(test, piston.east(2)).setItem(2, new ItemStack(Items.DIAMOND, 17));
            container(test, interrupted.east()).setItem(0, new ItemStack(Items.EMERALD, 21));
            extend(test, piston);
            extend(test, interrupted);
            test.assertBlockPresent(Blocks.MOVING_PISTON, piston.east(3));

            shulker.apply(false);
            test.getLevel().destroyBlock(test.absolutePos(interrupted.east(2)), true);
            var drops = test.getEntities(EntityType.ITEM, interrupted.east(2), 2).stream().map(ItemEntity::getItem).toList();
            test.assertTrue(drops.stream().noneMatch(s -> s.is(Items.EMERALD)), "Moving shulker leaked loose emeralds");
            var boxes = drops.stream().filter(s -> s.is(Items.SHULKER_BOX)).toList();
            test.assertTrue(boxes.size() == 1 && boxes.getFirst().getCount() == 1, "Moving shulker must drop one box");
            int emeralds = boxes.getFirst().getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .nonEmptyStream().filter(s -> s.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum();
            test.assertTrue(emeralds == 21, "Moving shulker dropped the wrong contents");
        } catch (RuntimeException | Error failure) {
            general.apply(oldGeneral);
            shulker.apply(oldShulker);
            throw failure;
        }

        test.startSequence().thenExecuteAfter(5, () -> {
            try {
                test.assertBlockPresent(Blocks.BLUE_SHULKER_BOX, piston.east(2));
                test.assertBlockPresent(Blocks.RED_SHULKER_BOX, piston.east(3));
                assertStack(test, piston.east(2), 2, Items.GOLD_INGOT, 13);
                assertStack(test, piston.east(3), 2, Items.DIAMOND, 17);
                shulker.apply(true);
                test.setBlock(piston.west(), Blocks.AIR);
            } catch (RuntimeException | Error failure) {
                general.apply(oldGeneral);
                shulker.apply(oldShulker);
                throw failure;
            }
        }).thenExecuteAfter(5, () -> {
            try {
                test.assertBlockPresent(Blocks.BLUE_SHULKER_BOX, piston.east());
                test.assertBlockPresent(Blocks.RED_SHULKER_BOX, piston.east(3));
                assertStack(test, piston.east(), 2, Items.GOLD_INGOT, 13);
                assertStack(test, piston.east(3), 2, Items.DIAMOND, 17);
            } finally {
                general.apply(oldGeneral);
                shulker.apply(oldShulker);
            }
        }).thenSucceed();
    }
}
