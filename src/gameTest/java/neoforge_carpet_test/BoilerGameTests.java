package neoforge_carpet_test;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import neoforge_carpet.compat.BoilerMember;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BoilerGameTests {
    @GameTest(template = "hopper_counter", batch = "better_boiler", timeoutTicks = 160)
    public static void boilerOutputAndWakeup(GameTestHelper test) {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var bottom = test.absolutePos(new BlockPos(3, 1, 1));
        var engine = bottom.east();
        level.setBlockAndUpdate(bottom.below(), Blocks.CAMPFIRE.defaultBlockState());
        for (int i = 0; i < 4; i++) level.setBlockAndUpdate(bottom.above(i), block("fluid_tank"));
        level.setBlockAndUpdate(engine.east(2), block("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        level.setBlockAndUpdate(engine, block("steam_engine").setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        test.runAfterDelay(32, () -> verify(test, bottom));
    }

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id)).defaultBlockState();
    }

    private static void verify(GameTestHelper test, BlockPos bottom) {
        var level = test.getLevel();
        var tank = (FluidTankBlockEntity) level.getBlockEntity(bottom);
        var member = (FluidTankBlockEntity) level.getBlockEntity(bottom.above());
        var engine = (SteamEngineBlockEntity) level.getBlockEntity(bottom.east());
        var shaft = (PoweredShaftBlockEntity) level.getBlockEntity(bottom.east(3));
        var rule = CarpetSettings.createBetterBoiler;
        boolean previous = rule.value();
        try {
            var ticker = new SmartBlockEntityTicker<>();
            var sleeper = (BoilerMember) member;
            test.assertTrue(tank.getTotalTankSize() == 4 && tank.boiler.attachedEngines == 1
                    && tank.boiler.passiveHeat && member.getControllerBE() == tank, "Boiler did not assemble");
            rule.applyForSession(false);
            test.assertTrue(!sleeper.carpet$canSleep(ticker), "Disabled optimization skipped a tank");
            var server = level.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "carpet create betterBoiler true");
            test.assertTrue(rule.value(), "Missing /carpet create betterBoiler command");
            test.assertTrue(sleeper.carpet$canSleep(ticker) && !((BoilerMember) tank).carpet$canSleep(ticker),
                    "Only a clean secondary tank should sleep");
            member.sendData();
            test.assertTrue(!sleeper.carpet$canSleep(ticker), "Queued sync did not wake tank");
            var water = tank.boiler.createHandler();
            for (int i = 0; i < 10; i++) {
                water.fill(new FluidStack(Fluids.WATER, 10), IFluidHandler.FluidAction.EXECUTE);
                tank.tick();
                engine.tick();
            }
            test.assertTrue(shaft.engineEfficiency == 0.125f, "Passive output missing");
            // The last water sample can notify neighbours and queue a fresh heat check.
            // Simulate a complete tank/engine tick before asserting a stable shaft.
            if (tank.boiler.needsHeatLevelUpdate) {
                tank.tick();
                engine.tick();
            }
            test.assertTrue(!tank.boiler.needsHeatLevelUpdate && shaft.engineEfficiency == 0.125f,
                    "Boiler did not settle after its water update");
            var key = shaft.enginePos;
            engine.tick();
            test.assertTrue(key == shaft.enginePos, "Stable engine rewrote shaft output");
            level.removeBlock(bottom.below(), false);
            tank.boiler.needsHeatLevelUpdate = true;
            tank.tick();
            engine.tick();
            test.assertTrue(shaft.engineEfficiency == 0, "Output remained after heat loss");
            level.setBlockAndUpdate(bottom.below(), Blocks.CAMPFIRE.defaultBlockState());
            tank.boiler.needsHeatLevelUpdate = true;
            tank.tick();
            engine.tick();
            test.assertTrue(shaft.engineEfficiency == 0.125f, "Heat recovery did not restore output");
            for (int i = 0; i < 105; i++) {
                tank.tick();
                engine.tick();
            }
            test.assertTrue(tank.boiler.waterSupply == 0 && shaft.engineEfficiency == 0, "Water window never expired");
            rule.applyForSession(false);
            key = shaft.enginePos;
            engine.tick();
            test.assertTrue(key != shaft.enginePos, "Switching off did not restore the original engine tick");
            rule.applyForSession(true);
            level.removeBlock(bottom.east(), false);
            tank.updateBoilerState();
            test.assertTrue(!sleeper.carpet$canSleep(ticker), "Detached tank remained asleep");
        } finally {
            rule.applyForSession(previous);
            level.removeBlock(bottom.above(3), false);
        }
        test.succeed();
    }
}
