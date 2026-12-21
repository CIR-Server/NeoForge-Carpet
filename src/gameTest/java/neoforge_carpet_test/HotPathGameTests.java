package neoforge_carpet_test;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import neoforge_carpet.rules.ai.FrogJumpIndex;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.rules.ai.MobOpportunities;
import neoforge_carpet.rules.commands.SpawnCandidate;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.behavior.LongJumpToPreferredBlock;
import net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos;
import net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos.PossibleJump;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HotPathGameTests {
    @GameTest(template = "hopper_counter", batch = "hot_border")
    public static void boundaryAndLerp(GameTestHelper test) {
        var rule = CarpetSettings.tickSyncedWorldBorders;
        boolean previous = rule.value();
        try {
            rule.applyForSession(false);
            var border = new WorldBorder();
            border.setCenter(-13, 7);
            border.setSize(40);
            test.assertTrue(border.getMinX() == -33 && border.getMaxX() == 7
                    && border.getMinZ() == -13 && border.getMaxZ() == 27
                    && border.isWithinBounds(-33, -13) && !border.isWithinBounds(7, 7)
                    && !border.isWithinBounds(0, 27), "vanilla inclusive/exclusive bounds");
            rule.applyForSession(true);
            border.lerpSizeBetween(40, 80, 1000);
            for (int i = 0; i < 10; i++) border.tick();
            test.assertTrue(border.getSize() == 60 && border.getMinX() == -43 && border.getMaxZ() == 37
                    && border.getLerpRemainingTime() > 0 && !border.getCollisionShape().isEmpty(), "lerp midpoint");
            for (int i = 0; i < 10; i++) border.tick();
            test.assertTrue(border.getSize() == 80 && border.getMaxX() == 27 && border.getMinZ() == -33
                    && border.getLerpRemainingTime() == 0, "lerp completion");
            border.lerpSizeBetween(80, 20, 500);
            border.setSize(30);
            border.tick();
            test.assertTrue(border.getSize() == 30, "static resize failed to cancel interpolation");
        } finally {
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "hot_spawning")
    public static void singleStructureRead(GameTestHelper test) {
        var level = test.getLevel();
        var pyramid = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.DESERT_PYRAMID);
        var piece = new DesertPyramidPiece(RandomSource.create(17), 0, 0);
        var pos = piece.getBoundingBox().getCenter();
        var chunk = new ChunkPos(pos);
        var start = new StructureStart(pyramid, chunk, 0, new PiecesContainer(List.of(piece)));
        class CountingStructures extends StructureManager {
            int queries;
            int starts;
            CountingStructures() { super(level, null, null); }
            @Override public Map<Structure, LongSet> getAllStructuresAt(BlockPos at) {
                queries++;
                return Map.of(pyramid, LongSets.singleton(chunk.toLong()));
            }
            @Override public void fillStartsForStructure(Structure type, LongSet refs, Consumer<StructureStart> visitor) {
                starts++;
                visitor.accept(start);
            }
            @Override public StructureStart getStructureAt(BlockPos at, Structure type) {
                throw new AssertionError("duplicate lookup for structure references");
            }
        }
        var manager = new CountingStructures();
        var biome = level.getBiome(test.absolutePos(BlockPos.ZERO));
        var gen = level.getChunkSource().getGenerator();
        var rule = CarpetSettings.huskSpawningInTemples;
        boolean previous = rule.value();
        try {
            rule.applyForSession(false);
            gen.getMobsAt(biome, manager, MobCategory.MONSTER, pos);
            rule.applyForSession(true);
            gen.getMobsAt(biome, manager, MobCategory.CREATURE, pos);
            test.assertTrue(manager.queries == 2 && manager.starts == 0, "inactive structure override");
            var monsters = gen.getMobsAt(biome, manager, MobCategory.MONSTER, pos).unwrap();
            test.assertTrue(manager.queries == 3 && manager.starts == 1 && monsters.size() == 1
                    && monsters.getFirst().type == EntityType.HUSK, "desert pyramid override or duplicate query");
        } finally {
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "hot_spawning")
    public static void spawnBiomeLifetime(GameTestHelper test) {
        var level = test.getLevel();
        var pos = new SpawnCandidate();
        pos.set(test.absolutePos(BlockPos.ZERO));
        var biome = level.getBiome(pos);
        pos.remember(level, biome);
        test.assertTrue(pos.take(level) == biome && pos.take(level) == null, "sample must be single-use");
        pos.remember(level, biome);
        pos.set(pos.getX(), pos.getY(), pos.getZ());
        test.assertTrue(pos.take(level) == null, "new attempt at same coordinates");
        pos.remember(level, biome);
        pos.setY(pos.getY() + 1);
        test.assertTrue(pos.take(level) == null, "changed candidate reused biome");
        pos.remember(level, biome);
        test.assertTrue(pos.take(level.getServer().getLevel(ServerLevel.NETHER)) == null, "dimension changed");
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "hot_spawning")
    public static void spawnValidationHonorsSecondEvent(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var pos = new SpawnCandidate();
        pos.set(test.absolutePos(new BlockPos(1, 2, 1)));
        var gen = level.getChunkSource().getGenerator();
        var selection = NaturalSpawner.class.getDeclaredMethod("getRandomSpawnMobAt", ServerLevel.class,
                StructureManager.class, ChunkGenerator.class, MobCategory.class, RandomSource.class, BlockPos.class);
        var validation = NaturalSpawner.class.getDeclaredMethod("canSpawnMobAt", ServerLevel.class,
                StructureManager.class, ChunkGenerator.class, MobCategory.class, MobSpawnSettings.SpawnerData.class, BlockPos.class);
        selection.setAccessible(true);
        validation.setAccessible(true);
        var cow = new MobSpawnSettings.SpawnerData(EntityType.COW, 1, 1, 1);
        int[] calls = {0};
        Consumer<LevelEvent.PotentialSpawns> listener = event -> {
            if (event.getLevel() != level || event.getMobCategory() != MobCategory.CREATURE || !pos.equals(event.getPos())) return;
            List.copyOf(event.getSpawnerDataList()).forEach(event::removeSpawnerData);
            if (++calls[0] == 1) event.addSpawnerData(cow);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, listener);
        try {
            var selected = (java.util.Optional<?>) selection.invoke(null, level, level.structureManager(), gen,
                    MobCategory.CREATURE, RandomSource.create(42), pos);
            test.assertTrue(selected.orElseThrow() == cow && pos.take(level) == level.getBiome(pos),
                    "species selection did not store the biome");
            pos.remember(level, level.getBiome(pos));
            boolean allowed = (boolean) validation.invoke(null, level, level.structureManager(), gen,
                    MobCategory.CREATURE, cow, pos);
            test.assertTrue(calls[0] == 2 && !allowed && pos.take(level) == null,
                    "candidate survived removal from the second event or retained its biome");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "hot_frog")
    public static void frogDrawOrder(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var frog = EntityType.FROG.create(level);
        frog.setPos(test.absolutePos(BlockPos.ZERO).getCenter());
        var behavior = new LongJumpToPreferredBlock<Frog>(UniformInt.of(100, 140), 2, 4, 3.5714288F,
                f -> SoundEvents.FROG_LONG_JUMP, BlockTags.FROG_PREFER_JUMP_TO, 0.5F, (f, at) -> true);
        var start = LongJumpToRandomPos.class.getDeclaredMethod("start", ServerLevel.class, Mob.class, long.class);
        start.setAccessible(true);
        start.invoke(behavior, level, frog, level.getGameTime());
        var field = LongJumpToRandomPos.class.getDeclaredField("jumpCandidates");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var candidates = (List<PossibleJump>) field.get(behavior);
        var index = LongJumpToRandomPos.class.getDeclaredField("carpet$jumpIndex");
        index.setAccessible(true);
        test.assertTrue(candidates.size() == 404 && index.get(behavior) instanceof FrogJumpIndex active
                && active.matches(candidates), "frog jump hook did not index vanilla candidates");
        for (long seed : new long[]{0L, 1L, 13L, 47L, -1L, Long.MAX_VALUE}) {
            var reference = new ArrayList<>(candidates);
            var indexed = new ArrayList<>(candidates);
            var draws = new FrogJumpIndex(indexed);
            var a = RandomSource.create(seed);
            var b = RandomSource.create(seed);
            while (!reference.isEmpty()) {
                var expected = WeightedRandom.getRandomItem(a, reference).orElseThrow();
                reference.remove(expected);
                test.assertTrue(draws.draw(b) == expected, "changed candidate order");
            }
            test.assertTrue(indexed.isEmpty() && !draws.matches(indexed) && a.nextLong() == b.nextLong(),
                    "jump search changed the random stream");
        }
        var state = new MobActivity(MobActivity.Mode.PASSIVE);
        state.skip(frog, level, false);
        frog.getBrain().setMemory(MemoryModuleType.LONG_JUMP_MID_JUMP, true);
        for (int i = 0; i < 10; i++) {
            frog.tickCount++;
            test.assertTrue(!state.skip(frog, level, false), "mid-jump AI stalled");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "hot_frog_cake")
    public static void frogCakePalette(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("mynethersdelight")) {
            var level = test.getLevel();
            var center = test.absolutePos(new BlockPos(2, 3, 1));
            var frog = EntityType.FROG.create(level);
            frog.setPos(center.getBottomCenter());
            var goalType = Class.forName("com.soytutta.mynethersdelight.common.entity.ia.EatMagmaCakeGoal");
            var goal = goalType.getConstructor(Frog.class).newInstance(frog);
            var find = goalType.getDeclaredMethod("findNearbyCake");
            find.setAccessible(true);
            for (int x = -10; x <= 10; x += 10) for (int z = -10; z <= 10; z += 10)
                level.getChunkAt(center.offset(x, 0, z));
            test.assertTrue(MobOpportunities.noMagmaCake(level, center, 10, 10) && find.invoke(goal) == null,
                    "empty magma cake area was not skipped");
            var cake = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mynethersdelight:magma_cake_block"));
            var near = center.east();
            var far = center.west(2);
            var oldNear = level.getBlockState(near);
            var oldFar = level.getBlockState(far);
            try {
                level.setBlock(far, cake.defaultBlockState(), 2);
                level.setBlock(near, cake.defaultBlockState(), 2);
                test.assertTrue(!MobOpportunities.noMagmaCake(level, center, 10, 10) && near.equals(find.invoke(goal)),
                        "nearest cake not found");
                var state = new MobActivity(MobActivity.Mode.PASSIVE);
                for (int i = 0; i < 10; i++) {
                    frog.tickCount++;
                    test.assertTrue(!state.skip(frog, level, false), "magma cake did not wake frog");
                }
                level.setBlock(near, oldNear, 2);
                test.assertTrue(far.equals(find.invoke(goal)), "stale cake target");
            } finally {
                level.setBlock(near, oldNear, 2);
                level.setBlock(far, oldFar, 2);
            }
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "hot_pipe")
    public static void pressurizedPipe(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) Pipes.run(test);
        test.succeed();
    }

    private static final class Pipes {
        private static final class Connections extends EnumMap<Direction, PipeConnection> {
            int scans;
            Connections() { super(Direction.class); }
            @Override public Collection<PipeConnection> values() {
                scans++;
                return super.values();
            }
        }

        static void run(GameTestHelper test) {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:fluid_pipe"));
            var owner = (SmartBlockEntity) ((EntityBlock) block).newBlockEntity(pos, block.defaultBlockState());
            owner.setLevel(level);
            var pipe = new FluidTransportBehaviour(owner) {
                @Override public boolean canHaveFlowToward(BlockState state, Direction d) { return true; }
            };
            var connections = new Connections();
            var side = new PipeConnection(Direction.EAST);
            connections.put(Direction.EAST, side);
            pipe.interfaces = connections;
            pipe.phase = FluidTransportBehaviour.UpdatePhase.IDLE;
            var rule = CarpetSettings.createBetterFluidNetwork;
            boolean previous = rule.value();
            var old = level.getBlockState(pos.east());
            try {
                level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
                test.assertTrue(side.determineSource(level, pos), "missing pipe source");
                rule.applyForSession(true);
                pipe.tick();
                test.assertTrue(connections.scans == 1, "dry pipe ran full transport");
                side.addPressure(true, 32);
                pipe.tick();
                test.assertTrue(connections.scans == 3, "pressure did not wake the pipe immediately");
                for (int i = 0; i < 20; i++) pipe.tick();
                test.assertTrue(connections.scans == 23, "busy pipe ran extra probes or skipped transport");
                side.wipePressure();
                pipe.phase = FluidTransportBehaviour.UpdatePhase.WAIT_FOR_PUMPS;
                pipe.tick();
                pipe.tick();
                test.assertTrue(pipe.phase == FluidTransportBehaviour.UpdatePhase.IDLE, "pump reset delayed");
                rule.applyForSession(false);
                connections.scans = 0;
                pipe.tick();
                test.assertTrue(connections.scans == 1, "disabled pipe hook");
            } finally {
                rule.applyForSession(previous);
                level.setBlockAndUpdate(pos.east(), old);
            }
        }
    }
}
