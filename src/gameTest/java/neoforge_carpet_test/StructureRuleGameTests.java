package neoforge_carpet_test;

import io.netty.channel.embedded.EmbeddedChannel;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.logistics.depot.EjectorBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import com.simibubi.create.content.trains.entity.Navigation;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.signal.SignalBlock;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.TrackEdgePoint;
import com.simibubi.create.content.trains.station.GlobalStation;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.createmod.catnip.data.IntAttached;
import net.createmod.catnip.data.Pair;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import neoforge_carpet.compat.DisplayLinks;
import neoforge_carpet.compat.PlotyardGuard;
import neoforge_carpet.compat.RuleModRequirements.Group;
import neoforge_carpet.compat.SableAccess;
import neoforge_carpet.compat.StructureLimits;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class StructureRuleGameTests {
    @GameTest(template = "hopper_counter")
    public static void structureSettingsAndLimits(GameTestHelper test) {
        for (var rule : List.of(CarpetSettings.createContraptionSpeedLimit, CarpetSettings.sableAssemblyBlockLimit,
                CarpetSettings.sableMaxActiveStructures)) {
            test.assertTrue(rule.defaultValue.equals("false") && rule.accepts("false") && rule.accepts("37")
                    && !rule.accepts("0") && !rule.accepts("-1") && !rule.accepts("1.5")
                    && !rule.accepts("2147483648"), rule.name + " has invalid bounds");
        }
        test.assertTrue(Group.SABLE.path(CarpetSettings.sablePreserveDisplayLinks).equals("sable preserveDisplayLinks")
                && Group.CREATE.path(CarpetSettings.createTrainIntersectionProtection).equals("create trainIntersectionProtection"),
                "Rule groups or leaf names changed");
        test.assertTrue(StructureLimits.inRange(3, -5, 4, 5) && !StructureLimits.inRange(4, 0, 4, 5)
                && !StructureLimits.inRange(0, 6, 0, 5), "Ejector limits must check horizontal and vertical separately");
        test.assertTrue(StructureLimits.approach(-2, 1.5) == -1 && StructureLimits.approach(2, 0.3) == 0
                && StructureLimits.approach(0.25, 1) == 0.25, "Cross signal braking changed direction or accelerated");
        var speed = CarpetSettings.createContraptionSpeedLimit;
        var previous = speed.value();
        try {
            speed.applyForSession("32");
            test.assertTrue(StructureLimits.cap(-1, test.getLevel(), false) == -0.0625F
                    && StructureLimits.cap(0.005F, test.getLevel(), false) == 0.005F, "Linear actuator speed cap");
        } finally {
            speed.applyForSession(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter")
    public static void createStructureHooks(GameTestHelper test) throws Exception {
        if (ModList.get().isLoaded("create")) CreateChecks.verify(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter")
    public static void sableReservedCoordinates(GameTestHelper test) {
        if (ModList.get().isLoaded("sable")) SableChecks.coordinates(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter")
    public static void sableAssemblyPreflight(GameTestHelper test) throws Exception {
        if (ModList.get().isLoaded("sable")) SableChecks.limits(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter")
    public static void sableCreateTransfers(GameTestHelper test) throws Exception {
        if (ModList.get().isLoaded("sable") && ModList.get().isLoaded("create")) SableChecks.transfer(test);
        test.succeed();
    }

    private static void place(ServerLevel level, BlockPos at, String id) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id));
        level.setBlockAndUpdate(at, block.defaultBlockState());
    }

    private static class CreateChecks {
        static void verify(GameTestHelper test) throws Exception {
            var level = test.getLevel();
            BlockPos pos = test.absolutePos(new BlockPos(1, 2, 1));
            place(level, pos, "mechanical_bearing");
            var bearing = (MechanicalBearingBlockEntity) level.getBlockEntity(pos);
            var speed = CarpetSettings.createContraptionSpeedLimit;
            var previous = speed.value();
            try {
                bearing.setSpeed(-128);
                speed.applyForSession("false");
                test.assertTrue(bearing.getAngularSpeed() < -20, "Bearing setup has no input speed");
                speed.applyForSession("16");
                test.assertTrue(Math.abs(bearing.getAngularSpeed() + 4.8F) < 0.001F, "Bearing mixin did not cap RPM");
            } finally {
                speed.applyForSession(previous);
            }
            place(level, pos, "weighted_ejector");
            var ejector = (EjectorBlockEntity) level.getBlockEntity(pos);
            var guard = EjectorBlockEntity.class.getDeclaredMethod("carpet$returnPointIfInvalid");
            guard.setAccessible(true);
            ejector.setTarget(2, 1);
            test.assertTrue(guard.invoke(ejector) == null, "Short launch was blocked");
            ejector.setTarget(8192, 0);
            test.assertTrue(guard.invoke(ejector) != null, "Long launch was accepted");
            var land = EjectorBlockEntity.class.getDeclaredMethod("placeItemAtTarget",
                    boolean.class, float.class, IntAttached.class);
            land.setAccessible(true);
            land.invoke(ejector, true, 3F, IntAttached.withZero(new ItemStack(Items.DIAMOND, 7)));
            var returned = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2),
                    e -> e.getItem().is(Items.DIAMOND));
            test.assertTrue(returned.size() == 1 && returned.getFirst().getItem().getCount() == 7
                    && returned.getFirst().getDeltaMovement().lengthSqr() == 0, "Invalid in-flight return");
            returned.getFirst().discard();
            junction(test);
        }

        static void junction(GameTestHelper test) throws Exception {
            // Exercise the injected end-of-tick hook with a resolved signal, without building a railway.
            var signal = new SignalBoundary();
            signal.setId(UUID.randomUUID());
            TrackGraph graph = new TrackGraph() {
                @Override
                public <T extends TrackEdgePoint> T getPoint(EdgePointType<T> type, UUID id) {
                    return type == EdgePointType.SIGNAL && signal.id.equals(id) ? (T) signal : null;
                }
            };
            var train = new Train(UUID.randomUUID(), UUID.randomUUID(), graph, List.of(), List.of(), false, 0);
            train.runtime.paused = false;
            var nav = train.navigation;
            nav.destination = new GlobalStation();
            nav.waitingForSignal = Pair.of(signal.id, true);
            nav.distanceToSignal = 0.5;
            train.speed = train.targetSpeed = -0.25;
            var handler = Arrays.stream(Navigation.class.getDeclaredMethods())
                    .filter(m -> m.getName().endsWith("carpet$holdAtBlockedJunction")).findFirst().orElseThrow();
            handler.setAccessible(true);
            var ci = new CallbackInfo("tick", false);
            var rule = CarpetSettings.createTrainIntersectionProtection;
            boolean previous = rule.value();
            try {
                rule.applyForSession(true);
                handler.invoke(nav, ci);
                test.assertTrue(train.speed == -0.25, "An ordinary signal was altered");
                signal.types.set(true, SignalBlock.SignalType.CROSS_SIGNAL);
                train.manualTick = true;
                handler.invoke(nav, ci);
                test.assertTrue(train.speed == -0.25, "Manual driving was altered");
                train.manualTick = false;
                handler.invoke(nav, ci);
                test.assertTrue(train.speed == 0 && train.targetSpeed == 0 && nav.ticksWaitingForSignal == 1,
                        "Train failed to wait or lost its rerouting clock");
            } finally {
                rule.applyForSession(previous);
            }
        }
    }

    private static class SableChecks {
        static void coordinates(GameTestHelper test) {
            var level = test.getLevel();
            var container = SubLevelContainer.getContainer(level);
            var origin = container.getOrigin();
            int shift = container.getLogPlotSize() + 4;
            int last = (1 << container.getLogSideLength()) - 1;
            var pos = new BlockPos((origin.x + last) << shift, 80, (origin.y + last) << shift);
            test.assertTrue(PlotyardGuard.unsafeSpawn(level, pos) && !PlotyardGuard.unsafeSpawn(level, BlockPos.ZERO),
                    "Invalid plot bounds");
            var channel = new EmbeddedChannel();
            try {
                var bot = PortGameTests.mockConnectedPlayer(level, "PlotGuardTest", channel);
                test.assertTrue(PlotyardGuard.reject(bot, level, pos.getX(), 80, pos.getZ()), "Guard rejected no plot");
                var before = bot.position();
                bot.teleportTo(pos.getX(), pos.getY(), pos.getZ());
                test.assertTrue(bot.position().equals(before), "Player entered stored plot coordinates at " + bot.position());
                bot.setRespawnPosition(level.dimension(), pos, 0, true, false);
                var result = bot.findRespawnPositionAndUseSpawnBlock(false, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING);
                test.assertTrue(!SableAccess.reserved(result.newLevel(), BlockPos.containing(result.pos())), "Unsafe respawn");
            } finally {
                channel.finishAndReleaseAll();
            }
        }

        static void limits(GameTestHelper test) throws Exception {
            var level = test.getLevel();
            var server = level.getServer();
            BlockPos a = test.absolutePos(new BlockPos(1, 2, 1));
            BlockPos b = a.east();
            level.setBlockAndUpdate(a, Blocks.SLIME_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
            var size = CarpetSettings.sableAssemblyBlockLimit;
            var count = CarpetSettings.sableMaxActiveStructures;
            var before = size.value();
            var beforeCount = count.value();
            int loaded = SableAccess.loaded(level);
            try {
                size.applyForSession("1");
                var source = server.createCommandSourceStack().withLevel(level).withPosition(a.getCenter());
                var dispatcher = server.getCommands().getDispatcher();
                test.assertTrue(dispatcher.findNode(List.of("sable", "assemble", "area")) != null, "Missing Sable command");
                try {
                    dispatcher.execute("sable assemble area ~ ~ ~ ~1 ~ ~", source);
                    test.fail("Sable assembly was not refused");
                } catch (CommandSyntaxException expected) {
                    test.assertTrue(expected.getMessage().contains("[Carpet]"), "Unexpected Sable error " + expected.getMessage());
                }
                if (ModList.get().isLoaded("simulated")) {
                    try {
                        SimAssemblyHelper.assembleFromSingleBlock(level, a.below(), a, true, false);
                        test.fail("Simulated assembly was not refused");
                    } catch (AssemblyException expected) {
                        test.assertTrue(expected.component.getString().contains("[Carpet]"), "Wrong Simulated error");
                    }
                }
                test.assertTrue(level.getBlockState(a).is(Blocks.SLIME_BLOCK) && level.getBlockState(b).is(Blocks.STONE)
                        && loaded == SableAccess.loaded(level), "Rejected assembly changed the world");
                count.applyForSession(Integer.toString(loaded + 1));
                test.assertTrue(StructureLimits.check(level, 1, 1, CarpetLanguage.serverDefault()) == null
                        && StructureLimits.check(level, 1, 2, CarpetLanguage.serverDefault()) != null, "Active structure boundary");
                dispatcher.execute("sable assemble shatter area ~ ~ ~ ~1 ~ ~", source);
                test.assertTrue(level.getBlockState(a).is(Blocks.SLIME_BLOCK) && level.getBlockState(b).is(Blocks.STONE)
                        && loaded == SableAccess.loaded(level), "Partial shatter");
            } finally {
                count.applyForSession(beforeCount);
                size.applyForSession(before);
            }
        }

        static void transfer(GameTestHelper test) throws Exception {
            var level = test.getLevel();
            var source = test.absolutePos(new BlockPos(1, 2, 1));
            var dest = source.east();
            var linkPos = source.south();
            level.setBlockAndUpdate(linkPos.below(), Blocks.STONE.defaultBlockState());
            place(level, linkPos, "display_link");
            var link = (DisplayLinkBlockEntity) level.getBlockEntity(linkPos);
            link.target(source);
            place(level, source, "mechanical_arm");
            var held = ArmBlockEntity.class.getDeclaredField("heldItem");
            held.setAccessible(true);
            held.set(level.getBlockEntity(source), new ItemStack(Items.EMERALD, 3));
            move(level, source, dest);
            test.assertTrue(level.getBlockState(source).isAir() && ((DisplayLinks.Link) link).carpet$rawTarget().equals(dest),
                    "Display link did not follow moved target");
            ItemStack stack = (ItemStack) held.get(level.getBlockEntity(dest));
            test.assertTrue(stack.is(Items.EMERALD) && stack.getCount() == 3
                    && level.getEntitiesOfClass(ItemEntity.class, new AABB(source).inflate(1),
                    e -> e.getItem().is(Items.EMERALD)).isEmpty(), "Mechanical arm lost or duplicated its held items");
            move(level, dest, source);
            test.assertTrue(((DisplayLinks.Link) link).carpet$rawTarget().equals(source), "Return link was lost");
        }

        static void move(ServerLevel level, BlockPos from, BlockPos to) {
            SubLevelAssemblyHelper.moveBlocks(level,
                    new SubLevelAssemblyHelper.AssemblyTransform(from, to, 0, Rotation.NONE, level), List.of(from));
        }
    }
}
