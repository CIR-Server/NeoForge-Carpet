package neoforge_carpet_test;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import neoforge_carpet.compat.BearingEnclosure;
import neoforge_carpet.compat.BearingOptimizer;
import neoforge_carpet.compat.CoveredBelt;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.lang3.tuple.MutablePair;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreateIdleGameTests {
    @GameTest(template = "hopper_counter", batch = "idle_bearing_timing")
    public static void bearingWarmup(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) Fixtures.warmup(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "idle_bearing_shell")
    public static void enclosureExcludesProducts(GameTestHelper test) {
        var level = test.getLevel();
        var pivot = test.absolutePos(new BlockPos(2, 2, 1));
        var box = new AABB(pivot);
        for (var side : Direction.values()) level.setBlockAndUpdate(pivot.relative(side), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(pivot, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pivot.above(), Blocks.COBBLESTONE.defaultBlockState());
        CompoundTag ignored = new CompoundTag();
        test.assertTrue(BearingEnclosure.check(level, box, pivot, ignored) == BearingEnclosure.Result.CLOSED, "Glass shell");
        ignored.putBoolean("minecraft:cobblestone", true);
        test.assertTrue(BearingEnclosure.check(level, box, pivot, ignored) == BearingEnclosure.Result.OPEN, "Generated stone sealed farm");
        level.setBlockAndUpdate(pivot.above(), Blocks.AIR.defaultBlockState());
        test.assertTrue(BearingEnclosure.check(level, box, pivot, ignored) == BearingEnclosure.Result.OPEN, "Open ceiling");
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "idle_belt")
    public static void coveredBelt(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) Fixtures.belt(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "idle_create_seat")
    public static void seatsAndActors(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) Fixtures.seats(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "idle_real_bearing")
    public static void rotatingMachine(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) Fixtures.machine(test);
        test.succeed();
    }

    private static class Fixtures {
        static void warmup(GameTestHelper test) {
            var state = new BearingOptimizer.Warmup();
            for (int t = 1; t <= 1200; t++) {
                test.assertTrue(state.sample(t, t % 360, false), "First minute not sampled per tick");
                test.assertTrue(state.record(false) == (t == 1200), "Premature start " + t);
            }
            test.assertTrue(state.sample(1201, 121, false) && state.record(true), "Active state lost after mob appeared");
            test.assertTrue(state.sample(1202, 121, false) && state.record(false), "Slowdown lost eligibility");
            test.assertTrue(state.sample(4800, 0, true) && state.record(false), "Interrupted rotor restarted its timer");
            state = new BearingOptimizer.Warmup();
            for (int t = 1; t <= 1200; t++) {
                test.assertTrue(state.sample(t, t % 360, false) && !state.record(t < 20), "Occupied warmup");
            }
            for (int t = 1201; t <= 3600; t++) {
                boolean sample = state.sample(t, t % 360, false);
                test.assertTrue(sample == (t % 40 == 0), "Expected a 40 tick interval at " + t);
                if (sample) test.assertTrue(state.record(t == 2400) == (t == 3600), "Expected 30 consecutive misses at " + t);
            }
            test.assertTrue(state.sample(3601, 1, false), "Stopped checking after optimization");
        }

        static void belt(GameTestHelper test) {
            var level = test.getLevel();
            var origin = test.absolutePos(new BlockPos(1, 2, 1));
            var rule = CarpetSettings.createCoveredBeltOptimization;
            var saved = rule.value();
            var data = (ServerLevelData) level.getLevelData();
            long time = level.getGameTime();
            try {
                rule.applyForSession(true);
                var base = AllBlocks.BELT.getDefaultState().setValue(BeltBlock.HORIZONTAL_FACING, Direction.EAST)
                        .setValue(BeltBlock.SLOPE, BeltSlope.HORIZONTAL);
                for (int i = 0; i < 3; i++) {
                    var pos = origin.east(i);
                    level.setBlock(pos, base.setValue(BeltBlock.PART, i == 0 ? BeltPart.START : i == 2 ? BeltPart.END : BeltPart.MIDDLE), 2);
                    level.setBlock(pos.above(), Blocks.GLASS.defaultBlockState(), 2);
                }
                for (int i = 0; i < 3; i++) {
                    var segment = (BeltBlockEntity) level.getBlockEntity(origin.east(i));
                    segment.setController(origin);
                    segment.beltLength = 3;
                    segment.index = i;
                }
                var first = (BeltBlockEntity) level.getBlockEntity(origin);
                var inventory = first.getInventory();
                var cover = (CoveredBelt) inventory;
                var item = new ItemEntity(level, origin.getX() + 0.5, origin.getY() + 0.8, origin.getZ() + 0.5, Items.APPLE.getDefaultInstance());
                item.setDeltaMovement(0, -0.1, 0);
                level.getBlockState(origin).entityInside(level, origin, item);
                test.assertTrue(!item.isRemoved() && cover.carpet$blocksLooseItems(), "Full glass cover not recognized");
                level.setBlock(origin.east(2).above(), Blocks.STONE_SLAB.defaultBlockState(), 2);
                data.setGameTime(time + 49);
                test.assertTrue(cover.carpet$blocksLooseItems(), "Early recheck");
                data.setGameTime(time + 50);
                inventory.tick();
                test.assertTrue(!cover.carpet$blocksLooseItems(), "Slab counted as full cover");
                level.setBlock(origin.east(2).above(), Blocks.STONE.defaultBlockState(), 2);
                data.setGameTime(time + 51);
                test.assertTrue(cover.carpet$blocksLooseItems(), "Restored cover ignored");
                inventory.addItem(new TransportedItemStack(Items.STONE.getDefaultInstance()));
                test.assertTrue(!cover.carpet$blocksLooseItems(), "Direct input ignored");
                inventory.tick();
                test.assertTrue(!inventory.getTransportedItems().isEmpty() && !cover.carpet$blocksLooseItems(), "Inventory not processed");
            } finally {
                data.setGameTime(time);
                rule.applyForSession(saved);
            }
        }

        static void machine(GameTestHelper test) {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(2, 2, 1));
            var state = AllBlocks.MECHANICAL_BEARING.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP);
            level.setBlock(pos, state, 2);
            var controller = (MechanicalBearingBlockEntity) level.getBlockEntity(pos);
            controller.setSpeed(16);
            var bearing = new BearingContraption(false, Direction.UP);
            bearing.bounds = new AABB(BlockPos.ZERO).inflate(1);
            bearing.anchor = pos.above();
            var block = new StructureBlockInfo(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), null);
            bearing.getBlocks().put(BlockPos.ZERO, block);
            var carrier = ControlledContraptionEntity.create(level, controller, bearing);
            controller.attach(carrier);
            var data = (ServerLevelData) level.getLevelData();
            var rule = CarpetSettings.createBearingCollisionOptimization;
            boolean saved = rule.value();
            long time = level.getGameTime();
            var mob = EntityType.PIG.create(level);
            var chunk = carrier.chunkPosition();
            var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "RotorVisitor"),
                    net.minecraft.server.level.ClientInformation.createDefault());
            try {
                rule.applyForSession(true);
                for (int i = 1; i <= 1200; i++) {
                    data.setGameTime(time + i);
                    carrier.setAngle(i % 360);
                    var result = BearingOptimizer.select(carrier);
                    test.assertTrue((result != null) == (i == 1200), "Controller warmup " + i);
                }
                mob.setPos(chunk.getMiddleBlockX() + 0.5, pos.getY() + 12, chunk.getMiddleBlockZ() + 0.5);
                level.addFreshEntity(mob);
                data.setGameTime(time + 1201);
                carrier.setAngle(121);
                test.assertTrue(BearingOptimizer.select(carrier) == null, "Open machine ignored nearby mob");
                var owner = (BearingOptimizer.Owner) controller;
                var cache = controller.saveWithoutMetadata(level.registryAccess());
                test.assertTrue(cache.getCompound(BearingOptimizer.KEY).contains("Closed"), "No cached result");
                mob.discard();
                data.setGameTime(time + 1202);
                carrier.setAngle(122);
                test.assertTrue(BearingOptimizer.select(carrier) != null, "Did not resume after mob left");
                controller.setSpeed(0);
                data.setGameTime(time + 1203);
                test.assertTrue(BearingOptimizer.select(carrier) == null, "Stationary rotor still filtered collisions");
                controller.disassemble();
                cache = controller.saveWithoutMetadata(level.registryAccess());
                owner.carpet$invalidateDrive();
                controller.loadWithComponents(cache, level.registryAccess());
                test.assertTrue(owner.carpet$drive(false) != null, "Stress stop lost block entity state");
                level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
                var rebuilt = new BearingContraption(false, Direction.UP);
                rebuilt.bounds = new AABB(BlockPos.ZERO).inflate(1);
                rebuilt.anchor = pos.above();
                rebuilt.getBlocks().put(BlockPos.ZERO, block);
                controller.setSpeed(16);
                carrier = ControlledContraptionEntity.create(level, controller, rebuilt);
                controller.attach(carrier);
                data.setGameTime(time + 1800);
                test.assertTrue(BearingOptimizer.select(carrier) != null, "Reassembled machine restarted the minute");
                test.assertTrue(controller.saveWithoutMetadata(level.registryAccess()).getCompound(BearingOptimizer.KEY)
                        .contains("Closed"), "Reassembly lost enclosure cache");
                player.setPos(pos.east(16).getCenter());
                level.players().add(player);
                data.setGameTime(time + 1801);
                carrier.setAngle(1);
                test.assertTrue(BearingOptimizer.select(carrier) == null && owner.carpet$drive(false) == null,
                        "Player entry did not invalidate the saved result");
                level.players().remove(player);
                controller.disassemble();
                owner.carpet$drive(true);
                var explosion = new net.minecraft.world.level.Explosion(level, null, pos.getX(), pos.getY(), pos.getZ(),
                        1f, false, net.minecraft.world.level.Explosion.BlockInteraction.KEEP);
                BearingOptimizer.explosion(new net.neoforged.neoforge.event.level.ExplosionEvent.Detonate(
                        level, explosion, new java.util.ArrayList<>()));
                test.assertTrue(owner.carpet$drive(false) == null, "Explosion did not reset stopped drive");
                owner.carpet$drive(true);
                level.players().add(player);
                controller.tick();
                test.assertTrue(owner.carpet$drive(false) == null, "Stopped drive missed nearby player");
            } finally {
                mob.discard();
                carrier.discard();
                data.setGameTime(time);
                level.players().remove(player);
                rule.applyForSession(saved);
            }
        }

        static void seats(GameTestHelper test) {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(2, 2, 1));
            var rule = CarpetSettings.createSeatMobOptimization;
            boolean saved = rule.value();
            try {
                rule.applyForSession(true);
                var seat = new SeatEntity(level);
                seat.setPos(pos.getCenter());
                var golem = EntityType.SNOW_GOLEM.create(level);
                golem.setPos(pos.getCenter());
                test.assertTrue(golem.startRiding(seat, true) && MobActivity.mode(golem) == MobActivity.Mode.SEAT, "Static seat");
                var sleep = new MobActivity(MobActivity.Mode.SEAT);
                golem.tickCount = 10;
                test.assertTrue(sleep.skip(golem, level, false), "Empty seat decision");
                var monster = EntityType.ZOMBIE.create(level);
                monster.setPos(pos.east().getCenter());
                level.addFreshEntity(monster);
                try {
                    golem.tickCount = 19;
                    test.assertTrue(sleep.skip(golem, level, false), "Scanned before 10 ticks");
                    golem.tickCount++;
                    test.assertTrue(!sleep.skip(golem, level, false), "Did not wake");
                } finally {
                    monster.discard();
                }
                golem.tickCount = 219;
                test.assertTrue(!sleep.skip(golem, level, false), "Slept early");
                golem.tickCount = 220;
                test.assertTrue(sleep.skip(golem, level, false), "Did not sleep after 200 ticks");
                golem.stopRiding();
                test.assertTrue(MobActivity.mode(golem) != MobActivity.Mode.SEAT, "Dismount");
                var state = AllBlocks.MECHANICAL_BEARING.getDefaultState();
                var controller = (MechanicalBearingBlockEntity) AllBlocks.MECHANICAL_BEARING.get().newBlockEntity(pos, state);
                controller.setLevel(level);
                var bearing = new BearingContraption(false, Direction.UP);
                bearing.bounds = new AABB(BlockPos.ZERO).inflate(2);
                bearing.anchor = pos.above();
                var drill = new StructureBlockInfo(BlockPos.ZERO, AllBlocks.MECHANICAL_DRILL.getDefaultState(), null);
                bearing.getBlocks().put(drill.pos(), drill);
                bearing.getBlocks().put(BlockPos.ZERO.east(), new StructureBlockInfo(BlockPos.ZERO.east(), Blocks.STONE.defaultBlockState(), null));
                bearing.getActors().add(MutablePair.of(drill, null));
                var carrier = ControlledContraptionEntity.create(level, controller, bearing);
                carrier.setPos(pos.above().getBottomCenter());
                var onlyActors = BearingOptimizer.actorShapes(bearing);
                test.assertTrue(onlyActors.size > 0 && onlyActors.size < bearing.getSimplifiedEntityColliders().size,
                        "Actor shape filtering changed working collisions");
                bearing.getSeats().add(BlockPos.ZERO);
                bearing.getSeatMapping().put(golem.getUUID(), 0);
                test.assertTrue(golem.startRiding(carrier, true) && MobActivity.mode(golem) == MobActivity.Mode.SEAT,
                        "Contraption seat mapping");
            } finally {
                rule.applyForSession(saved);
            }
        }
    }
}
