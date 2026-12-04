package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class FastRedstoneDustGameTests {
    private static final BlockPos SOURCE = new BlockPos(1, 1, 1);
    private static final BlockPos CUT = new BlockPos(4, 1, 1);
    private static final BlockPos REPEATER = new BlockPos(8, 1, 2);
    private static final BlockPos LAMP = REPEATER.south();
    private static final BlockPos LINK = new BlockPos(14, 1, 2);

    @GameTest(template = "hopper_counter")
    public static void fastDustPropagatesOverStepsAndNotifiesDevices(GameTestHelper test) {
        Block createLink = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:redstone_link")).orElse(null);
        var rule = CarpetSettings.fastRedstoneDust;
        boolean previous = rule.value();
        step(previous, () -> {
            rule.apply(true);
            for (int x = 1; x <= 17; x++) {
                test.setBlock(new BlockPos(x, 0, 1), Blocks.STONE);
            }
            test.setBlock(new BlockPos(6, 1, 1), Blocks.STONE);
            for (int x = 2; x <= 17; x++) {
                test.setBlock(wire(x), Blocks.REDSTONE_WIRE);
            }
            test.setBlock(REPEATER.below(), Blocks.STONE);
            test.setBlock(REPEATER, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.NORTH));
            test.setBlock(LAMP, Blocks.REDSTONE_LAMP);
            if (createLink != null) {
                test.setBlock(LINK.below(), Blocks.STONE);
                test.setBlock(LINK, createLink.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            }
            test.setBlock(SOURCE, Blocks.REDSTONE_BLOCK);
        });

        test.startSequence().thenExecuteAfter(6, () -> step(previous, () -> {
            assertLine(test, true);
            assertDevices(test, createLink, true);
            test.setBlock(CUT, Blocks.AIR);
        })).thenExecuteAfter(8, () -> step(previous, () -> {
            for (int x = 5; x <= 17; x++) {
                assertPower(test, x, 0);
            }
            assertDevices(test, createLink, false);
            test.setBlock(CUT, Blocks.REDSTONE_WIRE);
        })).thenExecuteAfter(6, () -> step(previous, () -> {
            assertLine(test, true);
            assertDevices(test, createLink, true);
            test.setBlock(SOURCE, Blocks.AIR);
        })).thenExecuteAfter(8, () -> step(previous, () -> {
            assertLine(test, false);
            assertDevices(test, createLink, false);
            rule.apply(false);
            test.setBlock(SOURCE, Blocks.REDSTONE_BLOCK);
        })).thenExecuteAfter(6, () -> {
            try {
                assertLine(test, true);
                assertDevices(test, createLink, true);
            } finally {
                rule.apply(previous);
            }
        }).thenSucceed();
    }

    private static void step(boolean previous, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | Error failure) {
            CarpetSettings.fastRedstoneDust.apply(previous);
            throw failure;
        }
    }

    private static BlockPos wire(int x) {
        return new BlockPos(x, x == 6 ? 2 : 1, 1);
    }

    private static void assertPower(GameTestHelper test, int x, int expected) {
        BlockPos pos = wire(x);
        test.assertBlockPresent(Blocks.REDSTONE_WIRE, pos);
        int power = test.getBlockState(pos).getValue(RedStoneWireBlock.POWER);
        test.assertTrue(power == expected, "Dust at " + pos + " measured " + power + ", expected " + expected);
    }

    private static void assertLine(GameTestHelper test, boolean powered) {
        for (int x = 2; x <= 17; x++) {
            assertPower(test, x, powered ? Math.max(17 - x, 0) : 0);
        }
    }

    private static void assertDevices(GameTestHelper test, Block createLink, boolean powered) {
        test.assertTrue(test.getBlockState(REPEATER).getValue(BlockStateProperties.POWERED) == powered,
                "Repeater did not follow the dust");
        test.assertTrue(test.getBlockState(LAMP).getValue(BlockStateProperties.LIT) == powered,
                "Lamp did not follow the repeater");
        if (createLink != null) {
            test.assertBlockPresent(createLink, LINK);
            test.assertTrue(test.getBlockState(LINK).getValue(BlockStateProperties.POWERED) == powered,
                    "Create redstone link did not follow the dust");
        }
    }
}
