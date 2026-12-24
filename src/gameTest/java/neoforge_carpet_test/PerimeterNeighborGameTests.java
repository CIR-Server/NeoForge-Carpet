package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import neoforge_carpet.rules.commands.FastTravelSpawning;
import neoforge_carpet.rules.commands.PerimeterMobEvents;
import neoforge_carpet.rules.commands.PerimeterSpawning;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import neoforge_carpet.rules.ai.MobActivity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static neoforge_carpet_test.PerimeterSpawnGameTests.*;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerimeterNeighborGameTests {
    private static void enabled(Runnable body) {
        var full = CarpetSettings.perimeterSpawnOptimization;
        var near = CarpetSettings.adjacentChunkOptimization;
        boolean wasFull = full.value(), wasNear = near.value();
        try {
            full.applyForSession(true);
            near.applyForSession(true);
            PerimeterSpawning.resetAll();
            body.run();
        } finally {
            near.applyForSession(wasNear);
            full.applyForSession(wasFull);
            PerimeterSpawning.resetAll();
        }
    }

    private static LevelChunk seed(GameTestHelper test, int x, int z) {
        var chunk = new LevelChunk(test.getLevel(), new ChunkPos(x, z));
        put(chunk, 0, 10, 0, Blocks.GLASS.defaultBlockState());
        prime(test, chunk, 100, 100);
        test.assertTrue(PerimeterSpawning.optimized(chunk), "anchor failed");
        return chunk;
    }

    private static int count(LevelChunk chunk, int start) {
        int count = 0;
        for (int t = start; t < start + 25; t++) if (PerimeterSpawning.allow(chunk, t)) count++;
        return count;
    }

    private static int inspect(LevelChunk chunk) {
        PerimeterSpawning.allow(chunk, 100);
        finishChecks();
        return count(chunk, 101);
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_band")
    public static void boundedSleepingCache(GameTestHelper test) {
        enabled(() -> {
            var level = test.getLevel();
            var events = net.neoforged.bus.api.BusBuilder.builder().build();
            PerimeterSpawning.register(events);
            var first = seed(test, 400, 400);
            var next = seed(test, 401, 400);
            var near = new LevelChunk(level, new ChunkPos(401, 401));
            events.post(new net.neoforged.neoforge.event.level.ChunkEvent.Unload(first));
            events.post(new net.neoforged.neoforge.event.level.ChunkEvent.Load(first, false));
            test.assertTrue(inspect(near) == 5, "same-instance load lost neighbor band");
            events.post(new net.neoforged.neoforge.event.level.ChunkEvent.Unload(first));
            try {
                // Fill only the history index, never generate thousands of chunks.
                var field = PerimeterSpawning.class.getDeclaredField("unloaded");
                field.setAccessible(true);
                var limit = PerimeterSpawning.class.getDeclaredField("MAX_SLEEPING");
                limit.setAccessible(true);
                @SuppressWarnings("unchecked")
                var map = (java.util.Map<Long, Object>) ((java.util.Map<?, ?>)field.get(null)).get(Level.OVERWORLD);
                Object entry = map.get(first.getPos().toLong());
                int cap = limit.getInt(null);
                for (int i = 1; i < cap; i++) map.put(ChunkPos.asLong(i, 901), entry);
                events.post(new net.neoforged.neoforge.event.level.ChunkEvent.Unload(next));
                test.assertTrue(map.size() == cap && !map.containsKey(first.getPos().toLong())
                        && map.containsKey(next.getPos().toLong()), "oldest entry was not evicted");
                test.assertTrue(count(near, 140) == 25, "evicted entry left a stale neighbor band");
                var old = new LevelChunk(level, first.getPos());
                events.post(new net.neoforged.neoforge.event.level.ChunkEvent.Load(old, false));
                test.assertTrue(PerimeterSpawning.allow(old, 150), "evicted chunk did not return to vanilla");
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_band")
    public static void adjacentCadenceAndPriority(GameTestHelper test) {
        enabled(() -> {
            var level = test.getLevel();
            var near = new LevelChunk(level, new ChunkPos(501, 501));
            seed(test, 500, 500);
            test.assertTrue(count(near, 1) == 25, "one anchor is not connected");
            var middle = seed(test, 501, 500);
            seed(test, 502, 500);
            PerimeterSpawning.allow(near, 26);
            PerimeterSpawning.runOneCheck();
            var pending = new LevelChunk(level, new ChunkPos(601, 602));
            queue(test, pending, 100, 100);
            for (int i = 0; i < 9; i++) PerimeterSpawning.runOneCheck();
            test.assertTrue(!PerimeterSpawning.optimized(pending) && count(near, 27) == 25,
                    "a full check must preempt an in-flight neighbor");
            PerimeterSpawning.runOneCheck();
            test.assertTrue(PerimeterSpawning.optimized(pending) && count(near, 52) == 25,
                    "finishing a full check must not also finish the neighbor");
            finishChecks();
            test.assertTrue(count(near, 101) == 5, "one fifth of eligible monster rounds");
            int periodic = 0;
            for (int t = 1; t <= 10; t++) if (PerimeterSpawning.allow(near, t * 400L, MobCategory.CREATURE)) periodic++;
            test.assertTrue(periodic == 2, "400 tick category starved");
            test.assertTrue(inspect(new LevelChunk(level, new ChunkPos(501, 502))) == 25, "ring propagated twice");
            middle.setBlockState(middle.getPos().getBlockAt(0, 10, 0), Blocks.AIR.defaultBlockState(), false);
            test.assertTrue(count(near, 4100) == 25, "broken chain did not restore normal spawning");
        });
        enabled(() -> {
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) seed(test, 500 + x, 500 + z);
            var corner = new LevelChunk(test.getLevel(), new ChunkPos(502, 502));
            test.assertTrue(inspect(corner) == 5, "2x2 corner missing");
            CarpetSettings.adjacentChunkOptimization.applyForSession(false);
            test.assertTrue(count(corner, 126) == 25, "toggle retained one-fifth rate");
        });
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_farms")
    public static void adjacentFarmExceptions(GameTestHelper test) {
        enabled(() -> {
            var level = test.getLevel();
            seed(test, 700, 700);
            seed(test, 701, 700);
            var at = new ChunkPos(700, 701);
            for (var block : List.of(Blocks.NETHER_PORTAL, Blocks.SPAWNER, Blocks.TRIAL_SPAWNER)) {
                var special = new LevelChunk(level, at);
                put(special, 15, 40, 15, block.defaultBlockState());
                test.assertTrue(inspect(special) == 25, "lost protection for " + block);
            }
            var roof = new LevelChunk(level, at);
            put(roof, 0, 40, 0, Blocks.STONE.defaultBlockState());
            put(roof, 0, 50, 0, Blocks.STONE.defaultBlockState());
            test.assertTrue(inspect(roof) == 25, "roofed platform");
            var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            for (var key : List.of(BuiltinStructures.SWAMP_HUT, BuiltinStructures.OCEAN_MONUMENT)) {
                var special = new LevelChunk(level, at);
                special.addReferenceForStructure(registry.getOrThrow(key), ChunkPos.asLong(698, 702));
                test.assertTrue(inspect(special) == 25 && !qualifies(test, special), "structure piece " + key);
                seed(test, 700, 700);
                seed(test, 701, 700);
            }
            registry.getOptional(ResourceLocation.parse("cataclysm:abandoned_spire")).ifPresent(structure -> {
                var special = new LevelChunk(level, at);
                special.addReferenceForStructure(structure, at.toLong());
                test.assertTrue(inspect(special) == 25, "Cataclysm structure");
            });
        });
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_guards", timeoutTicks = 640)
    public static void guardsRestoreSpawning(GameTestHelper test) {
        var level = test.getLevel();
        var at = flatChunk(test).getPos();
        // A terrain ticket may already say ENTITY_TICKING while entity I/O is still pending.
        boolean forcedHere = level.setChunkForced(at.x, at.z, true);
        test.startSequence().thenWaitUntil(() -> {
            if (test.getTick() >= 600 && forcedHere) level.setChunkForced(at.x, at.z, false);
            test.assertTrue(level.areEntitiesLoaded(at.toLong()), "guard fixture still loading entities");
        }).thenExecute(() -> {
            var chunk = level.getChunk(at.x, at.z);
            try {
                enabled(() -> {
                    seed(test, at.x + 1, at.z);
                    seed(test, at.x + 2, at.z);
                    var types = new ArrayList<EntityType<?>>(List.of(EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM));
                    BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("guardvillagers:guard")).ifPresent(types::add);
                    int t = 100;
                    for (var type : types) {
                        PerimeterSpawning.allow(chunk, t++);
                        finishChecks();
                        test.assertTrue(count(chunk, t) == 5, "empty farm border not throttled");
                        t += 25;
                        var mob = type.create(level);
                        mob.setPos(at.getMiddleBlockX() + .5, -59, at.getMiddleBlockZ() + .5);
                        try {
                            test.assertTrue(level.addFreshEntity(mob), "failed to add guard fixture " + type);
                            test.assertTrue(level.getEntity(mob.getUUID()) == mob,
                                    "guard not tracked " + type + " chunk=" + at + " actual=" + mob.chunkPosition()
                                            + " status=" + chunk.getFullStatus() + " loaded=" + level.areEntitiesLoaded(at.toLong())
                                            + " tick=" + level.isPositionEntityTicking(mob.blockPosition())
                                            + " reason=" + mob.getRemovalReason());
                            PerimeterSpawning.allow(chunk, t++);
                            finishChecks();
                            test.assertTrue(count(chunk, t) == 25, "guard not protected " + type);
                            t += 25;
                        } finally {
                            mob.discard();
                        }
                    }
                });
            } finally {
                if (forcedHere) level.setChunkForced(at.x, at.z, false);
            }
        }).thenSucceed();
    }

    static void mobRules(GameTestHelper test, LevelChunk chunk) {
        var level = test.getLevel();
        var pos = chunk.getPos().getBlockAt(2, 5, 2);
        test.assertTrue(!PerimeterMobEvents.blocked(level, pos, EntityType.ZOMBIE, true, MobSpawnType.NATURAL),
                "vanilla monster blocked");
        test.assertTrue(!PerimeterMobEvents.automatic(MobSpawnType.STRUCTURE)
                && !PerimeterMobEvents.automatic(MobSpawnType.SPAWNER)
                && !PerimeterMobEvents.automatic(MobSpawnType.SPAWN_EGG)
                && !PerimeterMobEvents.automatic(MobSpawnType.TRIAL_SPAWNER)
                && !PerimeterMobEvents.automatic(MobSpawnType.COMMAND), "manual or spawner exception");
        BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("cataclysm:koboleton")).ifPresent(type -> {
            for (var reason : List.of(MobSpawnType.NATURAL, MobSpawnType.EVENT, MobSpawnType.STRUCTURE, MobSpawnType.SPAWNER,
                    MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND)) {
                var event = new MobSpawnEvent.SpawnPlacementCheck(type, level, reason, pos, level.random, true);
                NeoForge.EVENT_BUS.post(event);
                test.assertTrue(event.getPlacementCheckResult() != PerimeterMobEvents.automatic(reason),
                        "Cataclysm spawn reason " + reason);
            }
            test.assertTrue(!PerimeterMobEvents.blocked(level, pos.offset(32, 0, 0), type, true, MobSpawnType.NATURAL),
                    "blocked outside full chunk");
        });
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_dimensions")
    public static void perimeterWorksEverywhereButBandOnlyInOverworld(GameTestHelper test) {
        enabled(() -> {
            for (var key : List.of(Level.NETHER, Level.END)) {
                var level = test.getLevel().getServer().getLevel(key);
                test.assertTrue(level != null, "missing dimension " + key);
                for (int x = 450; x <= 451; x++) {
                    var chunk = new LevelChunk(level, new ChunkPos(x, 450));
                    put(chunk, 0, 10, 0, Blocks.GLASS.defaultBlockState());
                    prime(test, chunk, 100, 100);
                    test.assertTrue(PerimeterSpawning.optimized(chunk) && !PerimeterSpawning.allow(chunk, 100),
                            "full rule failed in " + key);
                }
                test.assertTrue(inspect(new LevelChunk(level, new ChunkPos(450, 451))) == 25,
                        "secondary ring ran in " + key);
                test.assertTrue(inspect(new LevelChunk(test.getLevel(), new ChunkPos(450, 451))) == 25,
                        "anchors from other dimension leaked into overworld");
            }
            seed(test, 450, 450);
            seed(test, 451, 450);
            test.assertTrue(inspect(new LevelChunk(test.getLevel(), new ChunkPos(450, 451))) == 5, "overworld");
            test.assertTrue(inspect(new LevelChunk(test.getLevel().getServer().getLevel(Level.NETHER),
                    new ChunkPos(450, 451))) == 25, "overworld ring leaked to nether");
        });
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_structure_ai")
    public static void structureHostilesNeverSleep(GameTestHelper test) {
        var level = test.getLevel();
        var ai = CarpetSettings.hostileMobOptimization;
        var cities = CarpetSettings.shulkerSpawningInEndCities;
        boolean a = ai.value(), b = cities.value();
        try {
            ai.applyForSession(true);
            cities.applyForSession(false);
            for (var type : List.of(EntityType.PIGLIN_BRUTE, EntityType.ELDER_GUARDIAN, EntityType.SHULKER)) {
                var mob = (Mob) type.create(level);
                test.assertTrue(MobActivity.mode(mob) == null, "unmarked structure monster slept " + type);
            }
            var zombie = EntityType.ZOMBIE.create(level);
            test.assertTrue(MobActivity.mode(zombie) == MobActivity.Mode.HOSTILE, "ordinary hostile missed");
            var tag = new net.minecraft.nbt.CompoundTag();
            zombie.saveWithoutId(tag);
            tag.putString("neoforge:spawn_type", MobSpawnType.STRUCTURE.name());
            zombie.load(tag);
            test.assertTrue(zombie.getSpawnType() == MobSpawnType.STRUCTURE && MobActivity.mode(zombie) == null,
                    "structure marker lost after load");
        } finally {
            ai.applyForSession(a);
            cities.applyForSession(b);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "fast_travel_spawning")
    public static void movementAndMountains(GameTestHelper test) {
        var level = test.getLevel();
        test.assertTrue(!CarpetSettings.noSpawningWhileMovingFast.defaultValue
                && !CarpetSettings.adjacentChunkOptimization.defaultValue, "new rules must be opt-in");
        test.assertTrue(FastTravelSpawning.fast(2.25)
                && !FastTravelSpawning.fast(2.24), "speed threshold");
        for (int i = 0; i < 3; i++) {
            test.assertTrue(FastTravelSpawning.airborne(180, i == 0, i == 1, i == 2)
                    && !FastTravelSpawning.airborne(179.99, i == 0, i == 1, i == 2), "altitude condition");
        }
        test.assertTrue(!FastTravelSpawning.airborne(210, false, false, false), "standing at altitude");
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "Flyer"),
                ClientInformation.createDefault());
        var motion = new FastTravelSpawning.Motion();
        var frame = new ArrayList<FastTravelSpawning.Motion>();
        frame.add(motion);
        var ordinary = new ArrayList<FastTravelSpawning.Motion>();
        var center = new ChunkPos(900, 900);
        var chunk = new LevelChunk(level, center);
        var mountain = new LevelChunk(level, new ChunkPos(901, 900));
        put(mountain, 0, 150, 0, Blocks.STONE.defaultBlockState());
        double x = center.getMiddleBlockX(), z = center.getMiddleBlockZ();
        player.setPos(x, 60, z);
        motion.sample(player, 10);
        player.setPos(x + 1.5, 60, z);
        motion.sample(player, 11);
        test.assertTrue(FastTravelSpawning.canSkip(frame, ordinary, mountain, 11)
                && FastTravelSpawning.canSkip(frame, ordinary, chunk, 11), "fast near ground should ignore mountains");
        test.assertTrue(((FastTravelSpawning.Terrain) mountain).carpet$terrain() == 0,
                "fast path consulted mountain height");
        var normal = new FastTravelSpawning.Motion();
        normal.sample(player, 11);
        ordinary.add(normal);
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, mountain, 11), "stationary player lost spawns");
        var outside = new LevelChunk(level, new ChunkPos(909, 900));
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, outside, 11), "unrelated chunk blocked");
        player.setPos(x + 128, 60, z);
        normal.sample(player, 20);
        test.assertTrue(FastTravelSpawning.canSkip(frame, ordinary, chunk, 11), "128 block overlap boundary");
        player.setPos(x + 127.9, 60, z);
        normal.sample(player, 21);
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, chunk, 11), "missed nearby stationary player");
        ordinary.clear();
        player.setPos(x, 180, z);
        player.startFallFlying();
        motion.sample(player, 12);
        test.assertTrue(FastTravelSpawning.canSkip(frame, ordinary, mountain, 12), "fast high flight over mountains");
        motion.sample(player, 13);
        FastTravelSpawning.canSkip(frame, ordinary, chunk, 13);
        motion.sample(player, 14);
        test.assertTrue(FastTravelSpawning.canSkip(frame, ordinary, chunk, 14), "slow high flight over flat terrain");
        ordinary.add(normal);
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, mountain, 14), "overlapping player lost spawns");
        ordinary.clear();
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, chunk, 14), "slow flyer missed shared mountain");
        motion.sample(player, 15);
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, chunk, 15), "mountain not remembered");
        player.setPos(x + 1.5, 180, z);
        motion.sample(player, 16);
        test.assertTrue(FastTravelSpawning.canSkip(frame, ordinary, mountain, 16), "last mountain overrode speed");
        player.stopFallFlying();
        motion.sample(player, 17);
        test.assertTrue(!FastTravelSpawning.canSkip(frame, ordinary, chunk, 17), "stationary high player");
        put(chunk, 15, 120, 15, Blocks.GLASS.defaultBlockState());
        for (int i = 0; i < 8; i++) FastTravelSpawning.highTerrain(chunk, 40 + i);
        test.assertTrue(!FastTravelSpawning.highTerrain(chunk, 49), "Y=120 should not count");
        var high = center.getBlockAt(15, 121, 15);
        chunk.setBlockState(high, Blocks.STONE.defaultBlockState(), false);
        for (int i = 0; i < 8; i++) FastTravelSpawning.highTerrain(chunk, 50 + i);
        test.assertTrue(FastTravelSpawning.highTerrain(chunk, 59), "Y=121 not detected");
        chunk.setBlockState(high, Blocks.AIR.defaultBlockState(), false);
        for (int i = 0; i < 8; i++) FastTravelSpawning.highTerrain(chunk, 60 + i);
        test.assertTrue(!FastTravelSpawning.highTerrain(chunk, 69), "height cache not invalidated");
        test.succeed();
    }
}
