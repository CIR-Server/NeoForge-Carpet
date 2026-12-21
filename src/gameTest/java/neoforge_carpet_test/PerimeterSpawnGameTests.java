package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.commands.PerimeterSpawning;
import neoforge_carpet.rules.commands.SpawnControls;
import neoforge_carpet.rules.commands.SpawnTracking;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerimeterSpawnGameTests {
    // Construct private chunk sections so terrain tests do not touch the test arena.
    private static LevelChunk empty(ServerLevel level) {
        return new LevelChunk(level, new ChunkPos(-33, 47));
    }

    static void put(LevelChunk chunk, int x, int y, int z, BlockState block) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, block);
        chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE).update(x, y, z, block);
    }

    private static void floor(LevelChunk chunk, int y, BlockState block) {
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) put(chunk, x, y, z, block);
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_floor")
    public static void checksSurfaceBeforeCavities(GameTestHelper test) {
        var level = test.getLevel();
        var pit = empty(level);
        test.assertTrue(qualifies(test, pit), "void");
        floor(pit, 29, Blocks.GLASS.defaultBlockState());
        test.assertTrue(qualifies(test, pit), "proof surface below 30");
        put(pit, 15, 30, 15, Blocks.GLASS.defaultBlockState());
        test.assertTrue(!qualifies(test, pit), "Y=30 must fail even with a glass floor");
        put(pit, 15, 30, 15, Blocks.AIR.defaultBlockState());
        put(pit, 15, 29, 15, Blocks.STONE.defaultBlockState());
        test.assertTrue(!qualifies(test, pit), "one dark surface tile");
        put(pit, 15, 29, 15, Blocks.TINTED_GLASS.defaultBlockState());
        put(pit, 15, -45, 15, Blocks.STONE.defaultBlockState());
        test.assertTrue(!qualifies(test, pit), "dark lower layer below empty sections");
        put(pit, 15, -44, 15, Blocks.RED_CARPET.defaultBlockState());
        test.assertTrue(qualifies(test, pit), "carpet blocks the lower layer");
        put(pit, 15, -44, 15, Blocks.STONE_BUTTON.defaultBlockState());
        test.assertTrue(qualifies(test, pit), "button blocks the lower layer");

        var low = empty(level);
        floor(low, -35, Blocks.DEEPSLATE.defaultBlockState());
        test.assertTrue(!qualifies(test, low), "dark exposed ground below -20");
        var lower = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        floor(low, -34, lower);
        test.assertTrue(qualifies(test, low), "bottom slabs cover the entire floor");
        put(low, 0, -34, 0, lower.setValue(SlabBlock.TYPE, SlabType.TOP));
        test.assertTrue(!qualifies(test, low), "top slab is spawnable");
        put(low, 0, -34, 0, Blocks.WHITE_CARPET.defaultBlockState());
        put(low, 2, -34, 0, Blocks.OAK_BUTTON.defaultBlockState());
        test.assertTrue(qualifies(test, low), "mixed proof covers");
        test.succeed();
    }

    static LevelChunk flatChunk(GameTestHelper test) {
        var level = test.getLevel();
        var center = new ChunkPos(test.absolutePos(BlockPos.ZERO));
        // Other batches share this flat world. Pick a loaded, untouched chunk
        // outside the structures instead of assuming a particular grid offset.
        for (int radius = 2; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    var chunk = level.getChunkSource().getChunkNow(center.x + dx, center.z + dz);
                    if (chunk == null || chunk.hasAnyStructureReferences() || !chunk.getAllStarts().isEmpty()) continue;
                    int i = 0;
                    while (i < 256 && chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4)
                            == level.getMinBuildHeight() + 3) i++;
                    if (i == 256) return chunk;
                }
            }
        }
        throw new IllegalStateException("No free flat chunk next to the test arena");
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_light", timeoutTicks = 150)
    public static void onlyBlockLightCountsAboveAndBelowGround(GameTestHelper test) {
        var level = test.getLevel();
        // Use a loaded flat-world column away from the test arena for real light
        // propagation, with isolated chunk data for the candidate floors.
        var at = flatChunk(test).getPos();
        BlockPos feet = at.getBlockAt(3, 20, 3);
        BlockPos lamp = feet.east();
        BlockPos sky = at.getBlockAt(15, 20, 15);
        test.assertTrue(level.getBlockState(lamp).isAir(), "expected empty light fixture");
        level.setBlock(lamp, Blocks.GLOWSTONE.defaultBlockState(), 2);
        test.startSequence().thenWaitUntil(() -> {
            test.assertTrue(level.getBrightness(LightLayer.BLOCK, feet) > 0, "waiting for block light");
            test.assertTrue(level.getBrightness(LightLayer.SKY, sky) > 0
                    && level.getBrightness(LightLayer.BLOCK, sky) == 0, "waiting for a skylight-only control");
        }).thenExecute(() -> {
            try {
                var surface = new LevelChunk(level, at);
                put(surface, 15, 19, 15, Blocks.STONE.defaultBlockState());
                test.assertTrue(!qualifies(test, surface), "daylight must not count");
                put(surface, 15, 19, 15, Blocks.AIR.defaultBlockState());
                put(surface, 3, 19, 3, Blocks.STONE.defaultBlockState());
                test.assertTrue(qualifies(test, surface), "lit surface");
                var cavity = new LevelChunk(level, at);
                floor(cavity, 27, Blocks.GLASS.defaultBlockState());
                put(cavity, 3, 19, 3, Blocks.STONE.defaultBlockState());
                put(cavity, 4, 20, 3, Blocks.GLOWSTONE.defaultBlockState());
                test.assertTrue(qualifies(test, cavity), "lit lower layer");

                PerimeterSpawning.resetAll();
                prime(test, surface, 100, 100);
                prime(test, cavity, 100, 100);
                test.assertTrue(!PerimeterSpawning.allow(surface, 100) && !PerimeterSpawning.allow(cavity, 100),
                        "lit floor was not throttled");
                surface.setBlockState(feet.below(), Blocks.AIR.defaultBlockState(), false);
                test.assertTrue(!PerimeterSpawning.allow(surface, 101), "light-only floor invalidated by automation");
                cavity.setBlockState(lamp, Blocks.AIR.defaultBlockState(), false);
                test.assertTrue(PerimeterSpawning.allow(cavity, 101), "underground light removal did not wake chunk");
            } finally {
                level.setBlock(lamp, Blocks.AIR.defaultBlockState(), 2);
            }
        }).thenSucceed();
    }

    static void finishChecks() {
        // Advance the same single-slice worker used by ServerTickEvent.Post.
        for (int i = 0; i < 256; i++) PerimeterSpawning.runOneCheck();
    }

    static boolean qualifies(GameTestHelper test, LevelChunk chunk) {
        PerimeterSpawning.resetAll();
        prime(test, chunk, 100, 100);
        return PerimeterSpawning.optimized(chunk);
    }

    static void prime(GameTestHelper test, LevelChunk chunk, long end, int ticks) {
        queue(test, chunk, end, ticks);
        finishChecks();
    }

    static void queue(GameTestHelper test, LevelChunk chunk, long end, int ticks) {
        for (long t = end - ticks; t < end; t++) {
            test.assertTrue(PerimeterSpawning.allow(chunk, t) && PerimeterSpawning.allow(chunk, t),
                    "multiple groups in one tick must not shorten the observation period");
        }
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_window")
    public static void retriesAndInvalidation(GameTestHelper test) {
        var level = test.getLevel();
        var rule = CarpetSettings.perimeterSpawnOptimization;
        boolean old = rule.value();
        try {
            rule.applyForSession(true);
            var chunk = empty(level);
            put(chunk, 0, 18, 0, Blocks.GLASS.defaultBlockState());
            prime(test, chunk, 100, 100);
            for (long t = 100; t < 1299; t++) {
                test.assertTrue(!PerimeterSpawning.allow(chunk, t), "attempt before 1200 ticks elapsed");
            }
            test.assertTrue(PerimeterSpawning.allow(chunk, 1299) && PerimeterSpawning.allow(chunk, 1299)
                    && !PerimeterSpawning.allow(chunk, 1300) && !PerimeterSpawning.allow(chunk, 2498)
                    && PerimeterSpawning.allow(chunk, 2499), "probe and second retry");
            test.assertTrue(PerimeterSpawning.allow(empty(level), 1300), "state leaked to another chunk object");
            var edit = chunk.getPos().getBlockAt(0, 13, 0);
            chunk.setBlockState(edit, Blocks.STONE.defaultBlockState(), false);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 2500), "machine placement woke chunk");
            chunk.setBlockState(edit, Blocks.AIR.defaultBlockState(), false);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 2501), "machine mining woke chunk");
            chunk.setBlockState(edit.above(6), Blocks.STONE.defaultBlockState(), false);
            chunk.setBlockState(edit.above(5), Blocks.AIR.defaultBlockState(), false);
            test.assertTrue(PerimeterSpawning.allow(chunk, 2502), "original glass cover lost after temporary addition");
            prime(test, chunk, 2603, 100);
            test.assertTrue(PerimeterSpawning.allow(chunk, 2603), "new dark ground should stay active");
            chunk.setBlockState(edit.above(6), Blocks.AIR.defaultBlockState(), false);
            queue(test, chunk, 2704, 100);
            PerimeterSpawning.runOneCheck();
            test.assertTrue(PerimeterSpawning.allow(chunk, 2704), "scan budget exceeded");
            rule.applyForSession(false);
            rule.applyForSession(true);
            prime(test, chunk, 2805, 100);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 2805), "floor removed");
            rule.applyForSession(false);
            rule.applyForSession(true);
            test.assertTrue(PerimeterSpawning.allow(chunk, 2806), "rule toggle retained suppression");
        } finally {
            rule.applyForSession(old);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_player")
    public static void realPlayerEditsWakeChunk(GameTestHelper test) {
        var level = test.getLevel();
        var chunk = flatChunk(test);
        var pos = chunk.getPos();
        int y = level.getMinBuildHeight() + 4;
        var roof = pos.getBlockAt(7, y + 2, 7);
        var edit = roof.below();
        var rule = CarpetSettings.perimeterSpawnOptimization;
        boolean old = rule.value();
        // Cover the flat world's exposed grass only during this test.
        try {
            rule.applyForSession(true);
            PerimeterSpawning.resetAll();
            for (int i = 0; i < 256; i++) {
                chunk.setBlockState(pos.getBlockAt(i & 15, y, i >> 4), Blocks.GLASS.defaultBlockState(), false);
            }
            chunk.setBlockState(roof, Blocks.GLASS.defaultBlockState(), false);
            chunk.setBlockState(edit, Blocks.STONE.defaultBlockState(), false);
            var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "PitTester"),
                    ClientInformation.createDefault());
            prime(test, chunk, 100, 100);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 100), "covered chunk should be throttled");
            PerimeterNeighborGameTests.mobRules(test, chunk);
            test.assertTrue(player.gameMode.destroyBlock(edit) && level.isEmptyBlock(edit), "failed to mine test block");
            test.assertTrue(PerimeterSpawning.allow(chunk, 101), "player mining below cover did not wake chunk");
            prime(test, chunk, 201, 99);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 201), "expected a new inspection");
            var snapshot = BlockSnapshot.create(level.dimension(), level, edit);
            chunk.setBlockState(edit, Blocks.STONE.defaultBlockState(), false);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 202), "non-player placement woke chunk");
            NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(snapshot, Blocks.GLASS.defaultBlockState(), player));
            test.assertTrue(PerimeterSpawning.allow(chunk, 203), "player placement below cover did not wake chunk");
        } finally {
            rule.applyForSession(old);
            chunk.setBlockState(roof, Blocks.AIR.defaultBlockState(), false);
            chunk.setBlockState(edit, Blocks.AIR.defaultBlockState(), false);
            for (int i = 0; i < 256; i++) {
                chunk.setBlockState(pos.getBlockAt(i & 15, y, i >> 4), Blocks.AIR.defaultBlockState(), false);
            }
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_reload")
    public static void reloadRetainsOriginalCoverAndTimer(GameTestHelper test) {
        // Exercise the registered handlers without announcing artificial chunks
        // to the rest of the mods in the test server.
        var events = BusBuilder.builder().build();
        PerimeterSpawning.register(events);
        var rule = CarpetSettings.perimeterSpawnOptimization;
        boolean old = rule.value();
        try {
            rule.applyForSession(true);
            PerimeterSpawning.resetAll();
            var chunk = empty(test.getLevel());
            put(chunk, 5, -22, 6, Blocks.GLASS.defaultBlockState());
            prime(test, chunk, 100, 100);
            test.assertTrue(!PerimeterSpawning.allow(chunk, 100), "fixture not optimized");
            events.post(new ChunkEvent.Unload(chunk));
            var restored = empty(test.getLevel());
            put(restored, 5, -22, 6, Blocks.GLASS.defaultBlockState());
            events.post(new ChunkEvent.Load(restored, false));
            test.assertTrue(!PerimeterSpawning.allow(restored, 101) && !PerimeterSpawning.allow(restored, 1298)
                    && PerimeterSpawning.allow(restored, 1299) && !PerimeterSpawning.allow(restored, 1300),
                    "chunk reload changed the retry schedule");
            restored.setBlockState(restored.getPos().getBlockAt(5, -22, 6), Blocks.AIR.defaultBlockState(), false);
            test.assertTrue(PerimeterSpawning.allow(restored, 1301), "reload lost the watched surface");
            prime(test, restored, 1401, 99);
            test.assertTrue(!PerimeterSpawning.allow(restored, 1401), "fixture must enter optimization again");
            events.post(new ChunkEvent.Unload(restored));
            rule.applyForSession(false);
            rule.applyForSession(true);
            var fresh = empty(test.getLevel());
            events.post(new ChunkEvent.Load(fresh, false));
            test.assertTrue(PerimeterSpawning.allow(fresh, 1402), "disabled rule left an unloaded entry");
        } finally {
            rule.applyForSession(old);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_rounds")
    public static void naturalRoundsRespectCapsRatesAndMocking(GameTestHelper test) throws CommandSyntaxException {
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack();
        var rule = CarpetSettings.perimeterSpawnOptimization;
        boolean old = rule.value();
        long now = level.getGameTime();
        var local = new LocalMobCapCalculator(level.getChunkSource().chunkMap) {
            @Override public boolean canSpawn(MobCategory group, ChunkPos pos) {
                return group == MobCategory.MONSTER;
            }
        };
        var chunk = empty(level);
        var enabled = NaturalSpawner.createState(289, List.of(), (pos, consumer) -> consumer.accept(chunk), local);
        var capped = NaturalSpawner.createState(0, List.of(), (pos, consumer) -> consumer.accept(chunk), local);
        var commands = server.getCommands().getDispatcher();
        try {
            test.assertTrue(!rule.defaultValue && commands.execute("carpet perimeterSpawnOptimization true", source) > 0
                    && rule.value(), "rule registration, default or command");
            SpawnControls.clear();
            var capCheck = empty(level);
            prime(test, capCheck, now, 99);
            NaturalSpawner.spawnForChunk(level, capCheck, capped, true, true, true);
            SpawnControls.setRounds(MobCategory.MONSTER, 0);
            NaturalSpawner.spawnForChunk(level, capCheck, enabled, true, true, true);
            SpawnControls.setRounds(MobCategory.MONSTER, 2);
            SpawnControls.setMocking(true);
            NaturalSpawner.spawnForChunk(level, capCheck, enabled, true, true, true);
            test.assertTrue(PerimeterSpawning.allow(capCheck, now + 1), "capped, disabled or mocked rounds counted");
            SpawnControls.setMocking(false);
            prime(test, chunk, now, 99);
            NaturalSpawner.spawnForChunk(level, chunk, enabled, true, true, true);
            finishChecks();
            test.assertTrue(!PerimeterSpawning.allow(chunk, now + 1), "actual failed round missed");

            var sleeping = empty(level);
            prime(test, sleeping, now, 100);
            int[] capCalls = {0};
            var capObserver = new LocalMobCapCalculator(level.getChunkSource().chunkMap) {
                @Override public boolean canSpawn(MobCategory group, ChunkPos pos) {
                    capCalls[0]++;
                    return true;
                }
            };
            var counted = NaturalSpawner.createState(289, List.of(), (pos, c) -> c.accept(sleeping), capObserver);
            NaturalSpawner.spawnForChunk(level, sleeping, counted, true, true, true);
            test.assertTrue(capCalls[0] == 0 && !PerimeterSpawning.coolingDown(sleeping, now + 1199),
                    "sleeping chunk touched caps or missed its retry");
            NaturalSpawner.spawnForChunk(level, empty(level), counted, true, true, true);
            test.assertTrue(capCalls[0] > 0, "cap observation did not run for a normal chunk");
            SpawnTracking.start(level, null);
            NaturalSpawner.spawnForChunk(level, sleeping, enabled, true, true, true);
            test.assertTrue(!hasEmptyRounds(level, 2), "skipped rounds appeared in tracking");
            SpawnControls.setMocking(true);
            NaturalSpawner.spawnForChunk(level, sleeping, enabled, true, true, true);
            test.assertTrue(hasEmptyRounds(level, 2), "mocking did not bypass throttling");
            SpawnControls.setMocking(false);
            commands.execute("carpet perimeterSpawnOptimization false", source);
            NaturalSpawner.spawnForChunk(level, sleeping, enabled, true, true, true);
            test.assertTrue(hasEmptyRounds(level, 4), "disabled rule changed normal rates");
        } finally {
            SpawnControls.clear();
            SpawnTracking.clear();
            rule.applyForSession(old);
        }
        test.succeed();
    }

    private static boolean hasEmptyRounds(ServerLevel level, int count) {
        var server = level.getServer();
        var language = CarpetLanguage.byCode("en_us");
        return SpawnTracking.report(server, language).stream()
                .anyMatch(line -> line.getString().contains(" " + count + " empty,"));
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_success")
    public static void successfulSpawnAndScanBudget(GameTestHelper test) {
        var level = test.getLevel();
        var rule = CarpetSettings.perimeterSpawnOptimization;
        boolean old = rule.value();
        try {
            rule.applyForSession(true);
            long now = level.getGameTime();
            var origin = empty(level);
            var other = empty(level);
            var deferred = empty(level);
            for (var chunk : List.of(origin, other, deferred)) queue(test, chunk, now, 100);
            for (int i = 0; i < 20; i++) PerimeterSpawning.runOneCheck();
            test.assertTrue(!PerimeterSpawning.allow(origin, now) && !PerimeterSpawning.allow(other, now)
                    && PerimeterSpawning.allow(deferred, now), "scan budget must fail open");
            finishChecks();
            var mob = EntityType.SLIME.create(level);
            mob.setPos(origin.getPos().getMiddleBlockX(), 64, origin.getPos().getMiddleBlockZ());
            PerimeterSpawning.spawned(level, origin, mob);
            test.assertTrue(!PerimeterSpawning.allow(origin, now + 1) && !PerimeterSpawning.allow(other, now + 1),
                    "slime success must not wake an optimized chunk");
            PerimeterSpawning.resetAll();
            var counting = empty(level);
            prime(test, counting, now, 99);
            PerimeterSpawning.spawned(level, counting, mob);
            prime(test, counting, now + 101, 100);
            test.assertTrue(!PerimeterSpawning.allow(counting, now + 101), "failure count did not restart");
        } finally {
            rule.applyForSession(old);
        }
        test.succeed();
    }
}
