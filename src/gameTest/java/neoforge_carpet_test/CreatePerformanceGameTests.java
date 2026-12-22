package neoforge_carpet_test;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.deployer.DeployerMovementBehaviour;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.logistics.funnel.BeltFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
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
    @GameTest(template = "hopper_counter", batch = "create_arm_inputs")
    public static void armInspectsOnlyPresentStacks(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("create")) Fixtures.armInputs(test);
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

    @GameTest(template = "hopper_counter", batch = "create_defaults")
    public static void createOptimizationsAreOptIn(GameTestHelper test) {
        int checked = 0;
        for (var rule : CarpetSettings.rules()) {
            if (!rule.categories.contains("create") || !rule.categories.contains("optimization")) continue;
            test.assertTrue(Boolean.FALSE.equals(rule.defaultValue), "unexpected opt-out optimization " + rule.name);
            checked++;
        }
        test.assertTrue(checked >= 9, "missing Create optimization rules");
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "create_empty_belt")
    public static void emptyBeltKeepsDirectionAndInputs(GameTestHelper test) {
        var rule = CarpetSettings.createCoveredBeltOptimization;
        boolean old = rule.value();
        try {
            if (ModList.get().isLoaded("create")) Fixtures.emptyBelt(test);
        } finally {
            rule.applyForSession(old);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "create_funnel_fallback")
    public static void unknownFunnelInputNeverSleeps(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("create")) Fixtures.funnel(test);
        test.succeed();
    }

    private static class Fixtures {
        static void emptyBelt(GameTestHelper test) {
            for (boolean enabled : new boolean[]{false, true}) {
                CarpetSettings.createCoveredBeltOptimization.applyForSession(enabled);
                emptyBelt(test, enabled);
            }
        }

        static void emptyBelt(GameTestHelper test, boolean enabled) {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:belt"));
            var state = block.defaultBlockState().setValue(BeltBlock.HORIZONTAL_FACING, Direction.EAST);
            var type = ((EntityBlock) block).newBlockEntity(pos, state).getType();
            class Belt extends BeltBlockEntity {
                int movements;
                float rpm = 16;
                Belt() { super(type, pos, state); }
                @Override public float getSpeed() { return rpm; }
                @Override public Direction getMovementFacing() { movements++; return super.getMovementFacing(); }
            }
            var belt = new Belt();
            belt.setLevel(level);
            belt.setController(pos);
            belt.beltLength = 3;
            var inventory = new BeltInventory(belt);
            inventory.tick();
            boolean positive = inventory.write(level.registryAccess()).getBoolean("PositiveOrder");
            belt.movements = 0;
            inventory.tick();
            // CIR independently skips the empty item iterator after Create has updated the direction.
            // Only the unpatched Create baseline always calls getMovementFacing on an empty belt.
            if (enabled) {
                test.assertTrue(belt.movements == 0, "empty belt calculated movement");
            } else if (!ModList.get().isLoaded("create_cir_addition")) {
                test.assertTrue(belt.movements > 0, "Carpet changed the unoptimized Create movement loop");
            }
            test.assertTrue(positive == inventory.write(level.registryAccess()).getBoolean("PositiveOrder"),
                    "empty belt changed direction at constant speed, Carpet enabled=" + enabled);
            belt.rpm = -16;
            inventory.tick();
            test.assertTrue(positive != inventory.write(level.registryAccess()).getBoolean("PositiveOrder"),
                    "empty belt missed a direction change, Carpet enabled=" + enabled);
            belt.movements = 0;
            var input = new TransportedItemStack(Items.APPLE.getDefaultInstance());
            input.beltPosition = 1.5f;
            inventory.addItem(input);
            inventory.tick();
            test.assertTrue(belt.movements > 0 && input.beltPosition != 1.5f && inventory.getTransportedItems().size() == 1,
                    "queued item did not move on the first tick, Carpet enabled=" + enabled);
        }

        static void funnel(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 3, 1));
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:brass_belt_funnel"));
            var state = block.defaultBlockState().setValue(BeltFunnelBlock.SHAPE, BeltFunnelBlock.Shape.PUSHING);
            var type = ((EntityBlock) block).newBlockEntity(pos, state).getType();
            class Funnel extends FunnelBlockEntity {
                int filters;
                Funnel() { super(type, pos, state); }
                @Override public int getAmountToExtract() { filters++; return super.getAmountToExtract(); }
            }
            var rule = CarpetSettings.createBetterFunnel;
            boolean previous = rule.value();
            var data = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
            long time = data.getGameTime();
            var below = level.getBlockState(pos.below());
            var depot = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:depot"));
            try {
                level.setBlockAndUpdate(pos.below(), depot.defaultBlockState());
                var funnel = new Funnel();
                funnel.setLevel(level);
                var activate = FunnelBlockEntity.class.getDeclaredMethod("activateExtractingBeltFunnel");
                activate.setAccessible(true);
                rule.applyForSession(true);
                for (int i = 0; i < 5; i++) {
                    data.setGameTime(time + i);
                    activate.invoke(funnel);
                    test.assertTrue(funnel.filters == i + 1, "unexpected filter scan at tick " + i);
                }
                rule.applyForSession(false);
                data.setGameTime(time + 5);
                activate.invoke(funnel);
                test.assertTrue(funnel.filters == 6, "disabled funnel optimization retained a retry");
            } finally {
                rule.applyForSession(previous);
                data.setGameTime(time);
                level.setBlockAndUpdate(pos.below(), below);
            }
        }

        static void armInputs(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_arm"));
            var state = block.defaultBlockState();
            var type = ((EntityBlock) block).newBlockEntity(pos, state).getType();
            class Arm extends ArmBlockEntity {
                Arm() { super(type, pos, state); }
                int probe(ArmInteractionPoint point, int slot) { return getDistributableAmount(point, slot); }
            }
            var arm = new Arm();
            arm.setLevel(level);
            var depot = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:depot")).defaultBlockState();
            var at = pos.west();
            level.setBlockAndUpdate(at, depot);
            var inputType = ArmInteractionPointType.getPrimaryType(level, at, depot);
            var input = inputType.createPoint(level, at, depot);
            class Output extends ArmInteractionPoint {
                int probes;
                Output() { super(inputType, arm.getLevel(), arm.getBlockPos(), depot); }
                @Override public boolean isValid() { return true; }
                @Override public ItemStack insert(ArmBlockEntity owner, ItemStack stack, boolean simulate) {
                    probes++;
                    return ItemStack.EMPTY;
                }
            }
            var out = new Output();
            var outputs = ArmBlockEntity.class.getDeclaredField("outputs");
            outputs.setAccessible(true);
            outputs.set(arm, java.util.List.of(out));
            var rule = CarpetSettings.createBetterMechanicalArm;
            boolean previous = rule.value();
            try {
                rule.applyForSession(false);
                int normal = input.getSlotCount(arm);
                for (int i = 0; i < normal; i++) arm.probe(input, i);
                test.assertTrue(normal == 9 && out.probes == 9, "missing vanilla depot baseline");
                out.probes = 0;
                rule.applyForSession(true);
                test.assertTrue(input.getSlotCount(arm) == 0, "empty depot scanned");
                for (int i = 0; i < normal; i++) arm.probe(input, i);
                test.assertTrue(out.probes == 0, "offered empty stacks to output");
                var be = (DepotBlockEntity) level.getBlockEntity(at);
                var field = DepotBehaviour.class.getDeclaredField("processingOutputBuffer");
                field.setAccessible(true);
                var buffer = (ItemStackHandler) field.get(be.getBehaviour(DepotBehaviour.TYPE));
                buffer.setStackInSlot(7, new ItemStack(Items.APPLE, 3));
                test.assertTrue(input.getSlotCount(arm) == 9 && arm.probe(input, 8) == 3, "missed last processing slot");
                buffer.extractItem(7, 3, false);
                test.assertTrue(input.getSlotCount(arm) == 0, "stale buffer after pickup");
                be.setHeldItem(new ItemStack(Items.IRON_INGOT, 5));
                test.assertTrue(input.getSlotCount(arm) == 1 && arm.probe(input, 0) == 5 && out.probes == 2, "missed main stack");
                be.clearContent();
                test.assertTrue(input.getSlotCount(arm) == 0, "stale buffer after clear");
                rule.applyForSession(false);
                test.assertTrue(input.getSlotCount(arm) == normal, "disabled rule still trimmed depot");
            } finally {
                rule.applyForSession(previous);
            }
        }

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
            var rules = java.util.List.of(CarpetSettings.createBetterMechanicalArm, CarpetSettings.createBetterFunnel, CarpetSettings.createBetterChute,
                    CarpetSettings.createBetterFluidNetwork, CarpetSettings.createBetterMovingDeployer);
            var previous = rules.stream().map(r -> r.value()).toList();
            try {
                for (String key : new String[]{"betterMechanicalArm","betterFunnel","betterChute","betterFluidNetwork","betterMovingDeployer"})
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
                        test.assertTrue(arm.calls == 7, "arm scan count " + arm.calls);
                        CarpetSettings.createBetterMechanicalArm.applyForSession(false);
                        arm.tick();
                        test.assertTrue(arm.calls == 8, "disabled arm failed to wake");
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
