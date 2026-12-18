package neoforge_carpet_test;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.deployer.DeployerMovementBehaviour;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import neoforge_carpet.compat.CreateIdleRetry;
import neoforge_carpet.compat.CreatePipeState;
import neoforge_carpet.compat.MovingDeployer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreatePerformanceGameTests {
    @GameTest(template = "hopper_counter", batch = "retry_window")
    public static void boundedRetry(GameTestHelper test) {
        var retry = new CreateIdleRetry();
        var state = Blocks.STONE.defaultBlockState();
        for (int tick = 0; tick < 9; tick++) {
            boolean delayed = retry.defer(tick, state);
            test.assertTrue(delayed == (tick == 2 || tick == 3 || tick == 5 || tick == 6), "retry " + tick);
            if (!delayed) retry.record(tick < 7);
        }
        retry.record(true);
        test.assertTrue(!retry.defer(9, Blocks.GLASS.defaultBlockState()), "missed state change");
        retry.record(true);
        test.assertTrue(!retry.defer(12, state), "stale retry after gap");
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "create_idle")
    public static void checkCreateRules(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) { test.succeed(); return; }
        Fixtures.check(test);
    }

    @GameTest(template = "hopper_counter", batch = "create_arm_transfer")
    public static void armResumesTransfer(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) { test.succeed(); return; }
        Fixtures.transfer(test);
    }

    private static class Fixtures {
        static void transfer(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_arm"));
            var state = block.defaultBlockState();
            var type = ((EntityBlock) block).newBlockEntity(pos, state).getType();
            class Arm extends ArmBlockEntity {
                Arm() { super(type, pos, state); }
                @Override public float getSpeed() { return 256; }
                void lock(boolean value) { redstoneLocked = value; }
            }
            var arm = new Arm();
            arm.setLevel(level);
            // Connect actual Create depots. Only the motor and wiring are simulated.
            var depot = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:depot")).defaultBlockState();
            for (String side : new String[]{"inputs", "outputs"}) {
                var at = side.equals("inputs") ? pos.west() : pos.east();
                level.setBlockAndUpdate(at, depot);
                var point = ArmInteractionPointType.getPrimaryType(level, at, depot).createPoint(level, at, depot);
                var field = ArmBlockEntity.class.getDeclaredField(side);
                field.setAccessible(true);
                field.set(arm, java.util.List.of(point));
            }
            var input = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.west(), Direction.UP);
            var output = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.east(), Direction.UP);
            var rule = CarpetSettings.createBetterMechanicalArm;
            boolean previous = rule.value();
            rule.applyForSession(true);
            try {
                for (int i = 1; i <= 60; i++) {
                    int tick = i;
                    test.runAfterDelay(i, () -> {
                        try {
                            if (tick == 6) {
                                test.assertTrue(input.insertItem(0, new ItemStack(Items.IRON_INGOT, 7), false).isEmpty(), "input");
                                test.assertTrue(output.insertItem(0, new ItemStack(Items.STONE, 64), false).isEmpty(), "blocked output");
                            }
                            if (tick == 15) {
                                arm.lock(true);
                                test.assertTrue(output.extractItem(0, 64, false).getCount() == 64, "output changed");
                            }
                            if (tick == 25) arm.lock(false);
                            arm.tick();
                            if (tick == 24) test.assertTrue(input.getStackInSlot(0).getCount() == 7, "picked up while blocked or locked");
                            if (tick == 31) test.assertTrue(input.getStackInSlot(0).isEmpty(), "arm did not resume");
                            if (tick == 60) {
                                var result = output.getStackInSlot(0);
                                test.assertTrue(result.is(Items.IRON_INGOT) && result.getCount() == 7
                                        && input.getStackInSlot(0).isEmpty(), "wrong delivery " + result);
                                rule.applyForSession(previous);
                                test.succeed();
                            }
                        } catch (Throwable error) {
                            rule.applyForSession(previous);
                            throw error;
                        }
                    });
                }
            } catch (Throwable error) {
                rule.applyForSession(previous);
                throw error;
            }
        }

        static void check(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            var server = level.getServer();
            var rules = java.util.List.of(CarpetSettings.createBetterMechanicalArm, CarpetSettings.createBetterFunnel,
                    CarpetSettings.createBetterFluidNetwork, CarpetSettings.createBetterMovingDeployer);
            var previous = rules.stream().map(r -> r.value()).toList();
            try {
                for (String key : new String[]{"betterMechanicalArm","betterFunnel","betterFluidNetwork","betterMovingDeployer"})
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "carpet create " + key + " true");
                test.assertTrue(rules.stream().allMatch(r -> r.value()), "missing Create performance command");
                Class.forName("com.simibubi.create.content.kinetics.deployer.DeployerHandler");
                Class.forName("com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour");
                var info = new StructureBlockInfo(pos, Blocks.STONE.defaultBlockState(), new CompoundTag());
                var context = new MovementContext(level, info, null);
                var method = DeployerMovementBehaviour.class.getDeclaredMethod("getPlayer", MovementContext.class);
                method.setAccessible(true);
                Object actor = method.invoke(new DeployerMovementBehaviour(), context);
                test.assertTrue(actor instanceof MovingDeployer moving && moving.carpet$isMoving(), "moving actor not tagged");
                var stationary = new DeployerFakePlayer(level, null);
                test.assertTrue(!((MovingDeployer) stationary).carpet$isMoving(), "stationary deployer touched");

                level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
                var pipe = new PipeConnection(Direction.EAST);
                var check = (CreatePipeState) pipe;
                test.assertTrue(!check.carpet$dryInternal(), "unresolved endpoint slept");
                test.assertTrue(pipe.determineSource(level, pos) && check.carpet$dryInternal(), "blocked pipe stayed active");
                pipe.addPressure(true, 16);
                test.assertTrue(!check.carpet$dryInternal(), "pressure did not wake pipe");
                level.setBlockAndUpdate(pos.east(), BuiltInRegistries.BLOCK.get(
                        ResourceLocation.parse("create:fluid_tank")).defaultBlockState());
                pipe.wipePressure();
                test.assertTrue(pipe.determineSource(level, pos) && !check.carpet$dryInternal(), "tank endpoint slept");

                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_arm"));
                var state = block.defaultBlockState();
                var type = ((EntityBlock) block).newBlockEntity(pos, state).getType();
                class Arm extends ArmBlockEntity {
                    int calls;
                    Arm() { super(type, pos, state); }
                    // No simulated kinetic network. Keep the movement progression deterministic.
                    @Override public float getSpeed() { return 256; }
                    @Override protected void searchForItem() { calls++; }
                }
                var arm = new Arm();
                arm.setLevel(level);
                for (int i = 0; i < 10; i++) test.runAfterDelay(i + 1, arm::tick);
                test.runAfterDelay(12, () -> {
                    try {
                        test.assertTrue(arm.calls == 3, "arm scan count " + arm.calls);
                        CarpetSettings.createBetterMechanicalArm.applyForSession(false);
                        arm.tick();
                        test.assertTrue(arm.calls == 4, "disabled arm failed to wake");
                        test.succeed();
                    } finally {
                        for (int i = 0; i < rules.size(); i++) rules.get(i).applyForSession(previous.get(i));
                    }
                });
            } catch (Throwable error) {
                for (int i = 0; i < rules.size(); i++) rules.get(i).applyForSession(previous.get(i));
                throw error;
            }
        }
    }

    @GameTest(template = "hopper_counter", batch = "appgen_output")
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void replaceReceiver(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("appgen")) { test.succeed(); return; }
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("appgen:flux_cell"));
        var rule = CarpetSettings.appgenBetterFluxCell;
        boolean previous = rule.value();
        try {
            var server = level.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "carpet appgen betterFluxCell true");
            test.assertTrue(rule.value(), "missing appgen command");
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            var source = level.getBlockEntity(pos);
            var sides = (Set<Direction>) source.getClass().getMethod("getOutputSides").invoke(source);
            sides.clear();
            sides.add(Direction.EAST);
            var input = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.WEST);
            var ticker = (BlockEntityTicker) source;
            for (int round = 0; round < 2; round++) {
                level.setBlockAndUpdate(pos.east(), block.defaultBlockState());
                var receiver = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.east(), Direction.WEST);
                test.assertTrue(input.receiveEnergy(64, false) == 64, "input rejected FE");
                ticker.tick(level, pos, source.getBlockState(), source);
                test.assertTrue(receiver.getEnergyStored() == 64 && input.getEnergyStored() == 0, "stale receiver " + round);
                level.setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
            }
            test.succeed();
        } finally {
            rule.applyForSession(previous);
        }
    }
}
