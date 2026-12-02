package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TripwireGameTests {
    @GameTest(template = "hopper_counter", batch = "tripwire")
    public static void oldTripwireDisarmingCanBeRestored(GameTestHelper test) {
        var rule = CarpetSettings.tripwireDupeReintroduced;
        test.assertTrue(rule.defaultValue, "The tripwire restoration rule does not default to true");
        boolean previous = rule.value();
        try {
            rule.apply(false);
            BlockPos normal = placeWire(test, 3);
            cut(test, normal, true);
            test.assertBlockNotPresent(Blocks.TRIPWIRE, normal);

            rule.apply(true);
            BlockPos restored = placeWire(test, 9);
            cut(test, restored, true);
            test.assertBlockPresent(Blocks.TRIPWIRE, restored);
            test.assertBlockProperty(restored, TripWireBlock.DISARMED, true);

            BlockPos brokenByHand = placeWire(test, 15);
            cut(test, brokenByHand, false);
            test.assertBlockNotPresent(Blocks.TRIPWIRE, brokenByHand);
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "tripwire", timeoutTicks = 180)
    public static void restoredTripwireProducesStringRepeatedly(GameTestHelper test) {
        BlockPos wire = placeWire(test, 9);
        cut(test, wire, true);
        test.assertBlockProperty(wire, TripWireBlock.DISARMED, true);
        BlockPos firstGate = wire.north();
        BlockPos secondGate = firstGate.east();
        test.setBlock(firstGate.west(), Blocks.STONE);
        test.setBlock(secondGate.east(), Blocks.STONE);
        var holdingWater = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.NORTH)
                .setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.WATERLOGGED, true);
        for (BlockPos gate : new BlockPos[]{firstGate, secondGate}) {
            test.setBlock(gate.below(), Blocks.STONE);
            test.setBlock(gate.north(), Blocks.STONE);
            test.setBlock(gate, holdingWater);
        }
        var releasingWater = holdingWater.setValue(TrapDoorBlock.OPEN, false);
        AABB collectionArea = new AABB(test.absolutePos(wire)).inflate(5);
        int[] earlierCount = {0};
        test.startSequence().thenExecuteAfter(12, () -> {
            test.assertBlockProperty(wire.west(), TripWireHookBlock.ATTACHED, true);
            test.setBlock(secondGate, releasingWater);
            test.setBlock(firstGate, releasingWater);
        }).thenExecuteAfter(30, () -> {
            earlierCount[0] = countString(test, collectionArea);
            test.assertTrue(earlierCount[0] > 2, "The water feed did not duplicate string");
        }).thenExecuteAfter(30, () -> {
            test.assertTrue(countString(test, collectionArea) > earlierCount[0], "Production stopped while water was on");
            test.assertBlockPresent(Blocks.TRIPWIRE, wire);
            test.assertBlockPresent(Blocks.TRIPWIRE, wire.east());
            test.setBlock(firstGate, holdingWater);
            test.setBlock(secondGate, holdingWater);
        }).thenExecuteAfter(10, () -> earlierCount[0] = countString(test, collectionArea))
                .thenExecuteAfter(20, () -> {
                    test.assertTrue(countString(test, collectionArea) == earlierCount[0],
                            "The farm kept producing string after the gates closed");
                    test.setBlock(firstGate, releasingWater);
                    test.setBlock(secondGate, releasingWater);
                }).thenExecuteAfter(30, () -> {
                    test.assertTrue(countString(test, collectionArea) > earlierCount[0],
                            "The farm did not restart when the gates opened");
                }).thenSucceed();
    }

    private static int countString(GameTestHelper test, AABB area) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, area, item -> item.getItem().is(Items.STRING))
                .stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static BlockPos placeWire(GameTestHelper test, int x) {
        BlockPos hook = new BlockPos(x, 2, 2);
        test.setBlock(hook.west(), Blocks.STONE);
        test.setBlock(hook.east(4), Blocks.STONE);
        test.setBlock(hook, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, Direction.EAST));
        test.setBlock(hook.east(3), Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, Direction.WEST));
        test.setBlock(hook.east(), Blocks.TRIPWIRE);
        test.setBlock(hook.east(2), Blocks.TRIPWIRE);
        test.assertBlockProperty(hook, TripWireHookBlock.ATTACHED, true);
        return hook.east();
    }

    private static void cut(GameTestHelper test, BlockPos block, boolean shears) {
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(block);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        if (shears) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        }
        var state = level.getBlockState(pos);
        var destroyed = state.getBlock().playerWillDestroy(level, pos, state, player);
        destroyed.onDestroyedByPlayer(level, pos, player, true, level.getFluidState(pos));
    }
}
