package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class DistillationGameTests {
    private record Batch(int ticks, int consumed, int diesel, int gasoline) {}
    private static final Batch STALLED = new Batch(130, 0, 0, 0);

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    // Optional CDG classes are deliberately absent from the GameTest compilation classpath.
    private static FluidTank tank(Object blockEntity) throws ReflectiveOperationException {
        return (FluidTank) blockEntity.getClass().getField("tankInventory").get(blockEntity);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState heated(String heat) {
        BlockState state = block("create:blaze_burner").defaultBlockState();
        Property property = state.getProperties().stream().filter(p -> p.getPossibleValues().stream()
                .anyMatch(value -> value.toString().equalsIgnoreCase("kindled"))).findFirst().orElseThrow();
        return state.setValue(property, (Comparable) property.getValue(heat).orElseThrow());
    }

    private static void check(GameTestHelper test, String heat, int multiplier, int supply, int space, Batch expected)
            throws ReflectiveOperationException {
        var level = test.getLevel();
        var base = test.absolutePos(new BlockPos(4, 3, 1));
        var server = level.getServer();
        var oil = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("createdieselgenerators:crude_oil")).orElseThrow();
        var factor = multiplier + "x";
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withLevel(level),
                "carpet createDieselDistillationEfficiency " + factor);
        test.assertTrue(factor.equals(CarpetSettings.createDieselDistillationEfficiency.value()), "Factor rejected " + factor);
        try {
            level.setBlock(base.below(), heated(heat), 3);
            for (int i = 0; i < 3; i++) {
                level.setBlock(base.above(i), block("createdieselgenerators:distillation_tank").defaultBlockState(), 3);
            }
            var controller = level.getBlockEntity(base);
            var tick = controller.getClass().getMethod("tick");
            var input = tank(controller);
            var diesel = tank(level.getBlockEntity(base.above()));
            var gasoline = tank(level.getBlockEntity(base.above(2)));
            controller.getClass().getMethod("updateTemperature").invoke(controller);
            tick.invoke(controller);
            if (space >= 0) diesel.setCapacity(space);
            test.assertTrue(input.fill(new FluidStack(oil, supply), FluidAction.EXECUTE) == supply, "Tank capacity");
            int elapsed = 0;
            while (elapsed < STALLED.ticks() && input.getFluidAmount() == supply) {
                tick.invoke(controller);
                elapsed++;
            }
            var result = new Batch(elapsed, supply - input.getFluidAmount(), diesel.getFluidAmount(), gasoline.getFluidAmount());
            String label = heat + " " + factor + " supply=" + supply + " space=" + space;
            System.out.println("[CDG] " + label + " " + result);
            test.assertTrue(expected.equals(result), label + " got " + result);
        } finally {
            for (int i = 2; i >= -1; i--) level.setBlock(base.above(i), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @GameTest(template = "hopper_counter", batch = "diesel")
    public static void distillationBatches(GameTestHelper test) throws ReflectiveOperationException {
        var rule = CarpetSettings.createDieselDistillationEfficiency;
        test.assertTrue(rule.suggestions().equals(List.of("1x", "2x", "4x", "8x")), "Wrong distillation choices");
        test.assertTrue(!rule.accepts("0.5x") && rule.defaultValue.equals("1x"), "Removed multiplier accepted");
        if (!ModList.get().isLoaded("createdieselgenerators")) {
            test.succeed();
            return;
        }
        String old = rule.value();
        try {
            for (int scale : List.of(1, 2, 4, 8)) {
                check(test, "kindled", scale, 2400, -1, new Batch(60, 100 * scale, 50 * scale, 50 * scale));
                check(test, "seething", scale, 2400, -1, new Batch(40, 100 * scale, 75 * scale, 75 * scale));
            }
            check(test, "kindled", 1, 50, -1, STALLED);
            check(test, "kindled", 8, 800, 400, new Batch(60, 800, 400, 400));
            check(test, "kindled", 8, 799, -1, STALLED);
            check(test, "kindled", 8, 1600, 399, STALLED);
        } finally {
            rule.applyForSession(old);
        }
        test.succeed();
    }
}
