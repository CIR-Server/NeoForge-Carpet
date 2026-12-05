package neoforge_carpet_test;

import neoforge_carpet.rules.easy.BuddingBlocks;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class BuddingPistonGameTests {
    @GameTest(template = "hopper_counter")
    public static void buddingBlocksAreMovedByStickyPistons(GameTestHelper test) {
        List<Block> buds = new ArrayList<>(List.of(Blocks.BUDDING_AMETHYST));
        addIfLoaded(buds, "ae2:flawless_budding_quartz");
        addIfLoaded(buds, "ae2lt:flawless_budding_overload_crystal");
        addIfLoaded(buds, "neoecoae:flawless_budding_energized_crystal");
        addIfLoaded(buds, "extendedae:entro_budding_fully");
        addIfLoaded(buds, "extendedae_plus:lattra_budding_fully");
        addIfLoaded(buds, "appgen:budding_ember_flawless");
        for (Block block : buds) {
            test.assertTrue(block.defaultBlockState().is(BuddingBlocks.BUDDING_BLOCKS),
                    "Missing shared budding tag for " + BuiltInRegistries.BLOCK.getKey(block));
        }
        boolean old = CarpetSettings.movableAmethyst.value();
        BlockPos vanilla = test.absolutePos(new BlockPos(2, 2, 1));
        CarpetSettings.movableAmethyst.apply(false);
        try {
            test.assertTrue(!PistonBaseBlock.isPushable(Blocks.BUDDING_AMETHYST.defaultBlockState(),
                    test.getLevel(), vanilla, Direction.EAST, false, Direction.EAST),
                    "Default vanilla budding amethyst can be pushed");
        } finally {
            CarpetSettings.movableAmethyst.apply(old);
        }

        CarpetSettings.movableAmethyst.apply(true);
        try {
            for (int i = 0; i < buds.size(); i++) {
                BlockPos pos = piston(i);
                test.setBlock(pos, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
                test.setBlock(pos.east(), buds.get(i));
                test.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
            }
        } catch (RuntimeException | Error failure) {
            CarpetSettings.movableAmethyst.apply(old);
            throw failure;
        }
        test.startSequence().thenExecuteAfter(5, () -> {
            try {
                for (int i = 0; i < buds.size(); i++) {
                    BlockPos pos = piston(i);
                    test.assertBlockPresent(buds.get(i), pos.east(2));
                    test.setBlock(pos.west(), Blocks.AIR);
                }
            } catch (RuntimeException | Error failure) {
                CarpetSettings.movableAmethyst.apply(old);
                throw failure;
            }
        }).thenExecuteAfter(5, () -> {
            try {
                for (int i = 0; i < buds.size(); i++) {
                    test.assertBlockPresent(buds.get(i), piston(i).east());
                }
            } finally {
                CarpetSettings.movableAmethyst.apply(old);
            }
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "budding_tags")
    public static void acceptsBlocksThroughTheirTags(GameTestHelper test) {
        var rule = CarpetSettings.movableAmethyst;
        boolean previous = rule.value();
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 1));
        try {
            rule.applyForSession(false);
            test.assertTrue(!PistonBaseBlock.isPushable(Blocks.POPPY.defaultBlockState(), test.getLevel(),
                    pos, Direction.EAST, false, Direction.EAST), "The disabled rule changed the test flower's reaction");
            rule.applyForSession(true);
            test.assertTrue(PistonBaseBlock.isPushable(Blocks.POPPY.defaultBlockState(), test.getLevel(),
                    pos, Direction.EAST, false, Direction.EAST), "The shared tag did not grant movement");
            test.assertTrue(!PistonBaseBlock.isPushable(Blocks.BLUE_ORCHID.defaultBlockState(), test.getLevel(),
                    pos, Direction.EAST, false, Direction.EAST), "The rule selected an untagged flower");
        } finally {
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    private static BlockPos piston(int i) {
        return new BlockPos(1 + i % 5 * 4, 2, 1 + i / 5 * 2);
    }

    private static void addIfLoaded(List<Block> blocks, String key) {
        ResourceLocation id = ResourceLocation.parse(key);
        if (ModList.get().isLoaded(id.getNamespace())) {
            blocks.add(BuiltInRegistries.BLOCK.getOptional(id).orElseThrow(() -> new AssertionError("Missing " + id)));
        }
    }
}
