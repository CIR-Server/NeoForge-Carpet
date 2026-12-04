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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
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
        var holdingWater = placeWaterGates(test, firstGate, Direction.EAST, Direction.NORTH);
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

    @GameTest(template = "hopper_counter", batch = "tripwire_live_toggle", timeoutTicks = 120)
    public static void disablingRuleStopsRunningStringFarm(GameTestHelper test) {
        var rule = CarpetSettings.tripwireDupeReintroduced;
        test.assertTrue(rule.value(), "A fresh test server must start with the tripwire rule enabled");
        ChunkPos chunk = new ChunkPos(test.absolutePos(BlockPos.ZERO));
        BlockPos hook = test.relativePos(new BlockPos(chunk.getMiddleBlockX(), 100, chunk.getMinBlockZ() + 5));
        BlockPos wire = placeWire(test, hook, Direction.SOUTH);
        cut(test, wire, true);
        test.assertBlockProperty(wire, TripWireBlock.DISARMED, true);
        BlockPos firstGate = wire.west();
        BlockPos secondGate = firstGate.south();
        var releasingWater = placeWaterGates(test, firstGate, Direction.SOUTH, Direction.WEST)
                .setValue(TrapDoorBlock.OPEN, false);
        AABB collectionArea = new AABB(test.absolutePos(wire)).inflate(5);
        test.startSequence().thenExecuteAfter(12, () -> {
            test.setBlock(secondGate, releasingWater);
            test.setBlock(firstGate, releasingWater);
        }).thenExecuteAfter(30, () -> {
            test.assertTrue(countString(test, collectionArea) > 2, "The north-south farm did not duplicate string");
            test.assertBlockPresent(Blocks.TRIPWIRE, wire);
            test.assertBlockPresent(Blocks.TRIPWIRE, wire.south());
            var server = test.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "carpet tripwireDupeReintroduced false");
        }).thenExecuteAfter(25, () -> {
            try {
                test.assertTrue(!rule.value(), "The command did not disable the tripwire rule");
                test.assertBlockNotPresent(Blocks.TRIPWIRE, wire);
                test.assertBlockNotPresent(Blocks.TRIPWIRE, wire.south());
            } finally {
                rule.applyForSession(true);
            }
        }).thenSucceed();
    }

    private static BlockState placeWaterGates(GameTestHelper test, BlockPos firstGate,
                                              Direction alongWire, Direction awayFromWire) {
        BlockPos secondGate = firstGate.relative(alongWire);
        test.setBlock(firstGate.relative(alongWire.getOpposite()), Blocks.STONE);
        test.setBlock(secondGate.relative(alongWire), Blocks.STONE);
        BlockState holdingWater = Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, awayFromWire)
                .setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.WATERLOGGED, true);
        for (BlockPos gate : new BlockPos[]{firstGate, secondGate}) {
            test.setBlock(gate.below(), Blocks.STONE);
            test.setBlock(gate.relative(awayFromWire), Blocks.STONE);
            test.setBlock(gate, holdingWater);
        }
        return holdingWater;
    }

    private static int countString(GameTestHelper test, AABB area) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, area, item -> item.getItem().is(Items.STRING))
                .stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static BlockPos placeWire(GameTestHelper test, int x) {
        return placeWire(test, new BlockPos(x, 2, 2), Direction.EAST);
    }

    private static BlockPos placeWire(GameTestHelper test, BlockPos hook, Direction facing) {
        Direction opposite = facing.getOpposite();
        test.setBlock(hook.relative(opposite), Blocks.STONE);
        test.setBlock(hook.relative(facing, 4), Blocks.STONE);
        BlockState state = Blocks.TRIPWIRE_HOOK.defaultBlockState();
        test.setBlock(hook, state.setValue(TripWireHookBlock.FACING, facing));
        test.setBlock(hook.relative(facing, 3), state.setValue(TripWireHookBlock.FACING, opposite));
        test.setBlock(hook.relative(facing), Blocks.TRIPWIRE);
        test.setBlock(hook.relative(facing, 2), Blocks.TRIPWIRE);
        test.assertBlockProperty(hook, TripWireHookBlock.ATTACHED, true);
        return hook.relative(facing);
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
