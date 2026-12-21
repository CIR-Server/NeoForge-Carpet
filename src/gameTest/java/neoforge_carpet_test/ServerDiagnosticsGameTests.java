package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.compat.CirStorageSyncStats;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.ServerProfiles;
import neoforge_carpet.metrics.VillagerTracking;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.rules.commands.NaturalSpawnCollision;
import neoforge_carpet.rules.commands.SpawnControls;
import neoforge_carpet.rules.commands.SpawnTracking;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ServerDiagnosticsGameTests {
    @GameTest(template = "hopper_counter", batch = "carpet_suggestions")
    public static void completesRuleSubstringsAndValues(GameTestHelper test) throws CommandSyntaxException {
        var source = test.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
        test.assertTrue(suggestions(source, "carpet SHU").containsAll(
                List.of("shulkerSpawningInEndCities", "stackableShulkerBoxes")),
                "The root completion did not match both Shulker rules");
        test.assertTrue(suggestions(source, "carpet list spawninginend").contains("shulkerSpawningInEndCities"),
                "The list search did not complete a middle fragment");
        test.assertTrue(suggestions(source, "carpet setDefault clearinv").contains("fakePlayerClearInventory"),
                "setDefault did not complete a partial rule name");
        test.assertTrue(suggestions(source, "carpet fakeplayerclearinventory spawn").contains("firstSpawn")
                        && suggestions(source, "carpet setDefault fakePlayerClearInventory spa").contains("firstSpawn"),
                "Rule and startup values did not use case-insensitive substring completion");
        test.assertTrue(suggestions(source, "carpet counter t_bl").contains("light_blue")
                        && suggestions(source, "carpet mobcaps world").contains("minecraft:overworld"),
                "Counter colors or dimensions could not be searched");
        test.assertTrue(run(source, "carpet shu") >= 2, "A partial root query did not show the matching rules");

        if (net.neoforged.fml.ModList.get().isLoaded("create")) {
            test.assertTrue(suggestions(source, "carpet create overflow").contains("contraptionOverflow")
                            && suggestions(source, "carpet setDefault create contraptionOverflow pa").contains("pause")
                            && !suggestions(source, "carpet create").contains("createContraptionOverflow"),
                    "Grouped settings must complete the leaf and its values without flat rules");
        }
        if (net.neoforged.fml.ModList.get().isLoaded("createdieselgenerators")) {
            test.assertTrue(suggestions(source, "carpet cdg efficiency").contains("distillationEfficiency")
                            && suggestions(source, "carpet createdieselgenerators oilLocate ").contains("ops")
                            && !suggestions(source, "carpet create diesel").contains("dieselDistillationEfficiency"),
                    "The CDG alias and the full ID should resolve the same rules outside the Create group");
        }

        try {
            test.assertTrue(run(source, "carpet setDefault fakePlayerClearInventory true") > 0
                            && suggestions(source, "carpet removeDefault clearinv").contains("fakePlayerClearInventory"),
                    "A startup override could not be found with removeDefault");
            CommandSourceStack regular = source.withPermission(0);
            try {
                run(regular, "carpet fakePlayerClearInventory false");
            } catch (CommandSyntaxException ignored) {
                // The editing node is absent from this source's command tree.
            }
            test.assertTrue(CarpetSettings.fakePlayerClearInventory.value().equals("true"),
                    "A player without rule permissions changed a rule");
        } finally {
            run(source, "carpet removeDefault fakePlayerClearInventory");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "cir_storage_sync")
    public static void cirCompressionUsesNativeCountersInTheTabFooter(GameTestHelper test)
            throws ReflectiveOperationException, CommandSyntaxException {
        var player = viewer(test, "CirSyncReader");
        var wire = (CaptureConnection) player.connection;
        var language = CarpetLanguage.byCode("en_us");
        CarpetLanguage.setPreference(player, language);
        var output = new CommandOutput();
        var source = player.createCommandSourceStack().withSource(output);
        try {
            test.assertTrue(suggestions(source, "log cir").contains("cirStorageSync"), "The CIR logger did not complete");
            if (!ModList.get().isLoaded("create_cir_addition")) {
                run(source, "log cirStorageSync");
                test.assertTrue(output.has("Create CIR Addition is not installed!")
                        && !MetricsHud.isSubscribed(player, MetricsHud.Kind.CIR_STORAGE_SYNC),
                        "The logger subscribed with the add-on missing");
            } else {
                var type = Class.forName("com.cirserver.createciraddition.stats.CompressionStats");
                Object nativeStats = type.getMethod("get").invoke(null);
                var before = CirStorageSyncStats.read();
                type.getMethod("recordCompression", int.class, int.class, long.class, byte.class)
                        .invoke(nativeStats, 4096, 2048, 4_000_000L, (byte) 1);
                var sample = CirStorageSyncStats.read();
                test.assertTrue(sample.packets() == before.packets() + 1 && sample.savedBytes() == before.savedBytes() + 2048,
                        "The logger was not reading CIR's native compression counters");
                run(source, "log tps");
                run(source, "log cirStorageSync");
                var footer = wire.packets.stream().filter(ClientboundTabListPacket.class::isInstance)
                        .map(ClientboundTabListPacket.class::cast).reduce((first, last) -> last).orElseThrow().footer();
                test.assertTrue(footer.getString().startsWith("TPS ")
                        && footer.getString().contains(sample.format(language).getString())
                        && footer.getString().contains("ms/packet"), "CIR's native sample did not appear in the Tab footer");
            }
        } finally {
            MetricsHud.clearPlayer(player);
            CarpetLanguage.setPreference(player, null);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "cir_recovery_sync")
    public static void cirRecoverySynchronizesLaterPagesThroughTheMenu(GameTestHelper test)
            throws ReflectiveOperationException, CommandSyntaxException {
        if (!ModList.get().isLoaded("create_cir_addition")) {
            test.succeed();
            return;
        }
        var player = viewer(test, "CirRecoveryReader");
        var wire = (CaptureConnection) player.connection;
        var bin = Class.forName("com.cirserver.createciraddition.cleanup.TrashBin");
        var clear = bin.getMethod("clear");
        var set = bin.getMethod("setInstance", bin);
        var make = bin.getConstructor(List.class, int.class);
        clear.invoke(null);
        try {
            set.invoke(null, make.newInstance(Collections.nCopies(45, new ItemStack(Items.IRON_INGOT)), 300));
            set.invoke(null, make.newInstance(List.of(new ItemStack(Items.GOLD_INGOT)), 300));
            test.assertTrue(run(player.createCommandSourceStack(), "cir trashBin") > 0, "Could not open the native CIR bin");
            Object payload = wire.packets.stream().filter(ClientboundCustomPayloadPacket.class::isInstance)
                    .map(ClientboundCustomPayloadPacket.class::cast).map(ClientboundCustomPayloadPacket::payload)
                    .filter(packet -> packet.getClass().getSimpleName().equals("TrashBinSyncPayload")).findFirst().orElseThrow();
            List<?> firstPage = (List<?>) payload.getClass().getMethod("items").invoke(payload);
            test.assertTrue(firstPage.size() == 45 && player.containerMenu.getSlot(0).getItem().is(Items.IRON_INGOT),
                    "The opening packet included more than the first page");
            player.containerMenu.clicked(53, 0, ClickType.PICKUP, player);
            test.assertTrue(player.containerMenu.getSlot(0).getItem().is(Items.GOLD_INGOT),
                    "The native second page did not contain the later recovery batch");
        } finally {
            player.closeContainer();
            clear.invoke(null);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "server_load")
    public static void serverLoadUsesTheVanillaTabFooter(GameTestHelper test) throws ReflectiveOperationException, CommandSyntaxException {
        var player = viewer(test, "LoadReader");
        var wire = (CaptureConnection) player.connection;
        CarpetLanguage.setPreference(player, CarpetLanguage.byCode("en_us"));
        var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
        try {
            test.assertTrue(suggestions(source, "log server").contains("serverLoad"), "serverLoad did not complete");
            run(source, "log tps");
            run(source, "log serverLoad");
            var footer = wire.packets.stream().filter(ClientboundTabListPacket.class::isInstance)
                    .map(ClientboundTabListPacket.class::cast).reduce((first, last) -> last).orElseThrow().footer();
            test.assertTrue(footer.getString().startsWith("TPS ") && footer.getString().contains("\nCPU ")
                            && footer.getString().contains("Heap ") && footer.getString().contains(" GiB"),
                    "The load line did not appear alongside TPS in the vanilla footer");
            test.assertTrue(footer.getSiblings().stream().flatMap(line -> line.getSiblings().stream())
                            .anyMatch(value -> value.getString().contains("GiB") && value.getStyle().getColor() != null),
                    "Memory usage did not receive a load color");

            var sampleType = Class.forName("neoforge_carpet.metrics.ServerMetrics$LoadSample");
            var sampleConstructor = sampleType.getDeclaredConstructor(double.class, long.class, long.class);
            sampleConstructor.setAccessible(true);
            var format = sampleType.getDeclaredMethod("format", CarpetLanguage.class);
            format.setAccessible(true);
            var loads = List.of(0.29, 0.30, 0.50, 0.70, 0.80, 0.90, -1.0);
            var expected = List.of(ChatFormatting.GREEN, ChatFormatting.YELLOW, ChatFormatting.GOLD,
                    ChatFormatting.RED, ChatFormatting.DARK_RED, ChatFormatting.LIGHT_PURPLE, ChatFormatting.GRAY);
            for (int i = 0; i < loads.size(); i++) {
                long used = loads.get(i) < 0 ? 0L : (long) (loads.get(i) * 100);
                Component line = (Component) format.invoke(sampleConstructor.newInstance(loads.get(i), used, 100L),
                        CarpetLanguage.byCode("en_us"));
                var value = line.getSiblings().stream()
                        .filter(part -> part.getString().endsWith("%") || part.getString().equals("—"))
                        .findFirst().orElseThrow();
                test.assertTrue(value.getStyle().getColor().getValue() == expected.get(i).getColor(),
                        "CPU tier did not use the expected color for " + loads.get(i));
            }

            run(source, "log serverLoad");
            test.assertTrue(!MetricsHud.isSubscribed(player, MetricsHud.Kind.SERVER_LOAD)
                            && MetricsHud.isSubscribed(player, MetricsHud.Kind.TPS),
                    "Toggling serverLoad affected the TPS subscription");
        } finally {
            MetricsHud.clearPlayer(player);
            wire.close();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "native_profiles", timeoutTicks = 140)
    public static void profilesTickPhasesAndEntities(GameTestHelper test) throws CommandSyntaxException {
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, Blocks.HOPPER.defaultBlockState());
        var stand = EntityType.ARMOR_STAND.create(level);
        stand.setNoGravity(true);
        stand.moveTo(Vec3.atBottomCenterOf(pos.above()));
        level.addFreshEntity(stand);

        var output = new CommandOutput();
        var source = level.getServer().createCommandSourceStack().withSource(output);
        test.assertTrue(run(source, "profile health 20") == 1, "Could not start the health profile");
        var health = ServerProfiles.sampler(level.getServer());
        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(output.has("Other server work"), "Waiting for the health report"))
                .thenExecute(() -> {
                    test.assertTrue(output.has("Average server tick over 20 ticks")
                                    && output.has("minecraft:overworld"), "Health profile omitted server or dimension timing");
                    String levels = "root\u001elevels";
                    var world = health.getResults().getTimes(levels).stream()
                            .filter(row -> row.name.contains("minecraft:overworld")).findFirst().orElseThrow();
                    String tick = levels + "\u001e" + world.name + "\u001etick\u001e";
                    test.assertTrue(health.getEntry(tick + "blockEntities") != null
                                    && health.getEntry(tick + "blockEntities\u001eminecraft:hopper") == null
                                    && health.getEntry(tick + "entities\u001etick") == null,
                            "Health sampler still timed individual block entities or mobs");
                    output.lines.clear();
                    try {
                        run(source, "profile entities 20");
                    } catch (CommandSyntaxException ex) {
                        throw new IllegalStateException(ex);
                    }
                })
                .thenWaitUntil(() -> test.assertTrue(output.has("Top 10 by time per server tick"), "Waiting for entity profiles"))
                .thenExecute(() -> {
                    test.assertTrue(output.has("minecraft:armor_stand") && output.has("minecraft:hopper block entity")
                                    && output.has("updates/t") && output.has("µs/update"),
                            "The entity profile omitted a ticking entity, block entity or per-update cost");
                    output.lines.clear();
                    try {
                        run(source, "profile blockEntities 20");
                    } catch (CommandSyntaxException ex) {
                        throw new IllegalStateException(ex);
                    }
                })
                .thenWaitUntil(() -> test.assertTrue(output.has("Top 10 block entities"), "Waiting for block entities"))
                .thenExecute(() -> {
                    stand.discard();
                    test.assertTrue(output.has("by type") && output.has("minecraft:hopper block entity")
                                    && output.has("updates/t") && !output.has("minecraft:armor_stand"),
                            "Block-only rankings included mobs or omitted ticking hoppers");
                })
                .thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "perimeter_scan", timeoutTicks = 240)
    public static void scansLoadedSpawnCandidatesWithoutAddingProbe(GameTestHelper test) throws CommandSyntaxException {
        var level = test.getLevel();
        BlockPos anchor = test.absolutePos(new BlockPos(1, 1, 1));
        BlockPos center = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 5, anchor.getZ());
        level.setBlockAndUpdate(center.below(32), Blocks.STONE.defaultBlockState());
        var output = new CommandOutput();
        var source = level.getServer().createCommandSourceStack().withSource(output);
        String command = "perimeterinfo " + center.getX() + " " + center.getY() + " " + center.getZ() + " minecraft:zombie";
        test.assertTrue(run(source, command) == 1, "The perimeter scan did not start");
        test.assertTrue(run(source, command) == 0 && output.has("already running"), "Concurrent perimeter scans were accepted");
        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(output.has("matching spaces"), "Waiting for the perimeter report"))
                .thenExecute(() -> {
                    test.assertTrue(output.has("Potential ground spaces — 1"), "The isolated high-altitude platform was not counted");
                    test.assertTrue(level.getEntities(EntityType.ZOMBIE, entity -> entity.getY() > center.getY() - 128).isEmpty(),
                            "The diagnostic inserted a probe mob into the level");
                }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "villager_tracking")
    public static void tracksVillagerWithoutRenamingIt(GameTestHelper test) throws CommandSyntaxException, ReflectiveOperationException {
        var level = test.getLevel();
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
        var player = viewer(test, "TrackReader");
        var wire = (CaptureConnection) player.connection;
        var villager = EntityType.VILLAGER.create(level);
        var name = Component.literal("Named villager");
        villager.setCustomName(name);
        villager.setCustomNameVisible(false);
        villager.getInventory().setItem(0, new ItemStack(Items.BREAD, 6));
        villager.moveTo(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(1, 2, 1))));
        level.addFreshEntity(villager);
        addTrackingViewer(villager, wire);
        try {
            test.assertTrue(run(source, "track villager breeding") == 1
                            && run(source, "track minecraft:villager iron_golem_spawning") == 1,
                    "Both villager tracking aspects should start");
            villager.getBrain().setMemoryWithExpiry(MemoryModuleType.GOLEM_DETECTED_RECENTLY, true, 60L);
            villager.tickCount = 19;
            level.tickNonPassenger(villager);
            String trackingLabel = wire.latestLabel(villager);
            test.assertTrue(trackingLabel.contains("♨ 2") && trackingLabel.contains("☽")
                            && name.equals(villager.getCustomName()) && !villager.isCustomNameVisible(),
                    "The vanilla tracking packet did not carry both aspects or changed the stored name");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH));
            villager.mobInteract(player, InteractionHand.MAIN_HAND);
            test.assertTrue(villager.getInventory().getItem(0).getCount() == 6,
                    "A player without tracking permission consumed the villager's food");
            String trackPermission = CarpetSettings.commandTrackAI.value();
            CarpetSettings.commandTrackAI.applyForSession("true");
            try {
                var result = villager.mobInteract(player, InteractionHand.MAIN_HAND);
                int foodLeft = villager.getInventory().getItem(0).getCount();
                test.assertTrue(result.consumesAction() && foodLeft == 0,
                        "The breeding diagnostic left " + foodLeft + " bread with result " + result);
            } finally {
                CarpetSettings.commandTrackAI.applyForSession(trackPermission);
            }

            test.assertTrue(run(source, "track villager clear") == 1
                            && wire.latestLabel(villager).equals(name.getString())
                            && !VillagerTracking.active(villager, VillagerTracking.Aspect.BREEDING),
                    "Clearing tracking did not restore the real label");
        } finally {
            VillagerTracking.clear(level.getServer());
            villager.discard();
            wire.close();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "spawn_round_controls")
    public static void controlsNaturalSpawnRoundsAndCaps(GameTestHelper test) throws CommandSyntaxException {
        var level = test.getLevel();
        var server = level.getServer();
        var output = new CommandOutput();
        var source = server.createCommandSourceStack().withSource(output);
        var chunk = level.getChunkAt(test.absolutePos(BlockPos.ZERO));
        var localCaps = new LocalMobCapCalculator(level.getChunkSource().chunkMap) {
            @Override
            public boolean canSpawn(MobCategory category, ChunkPos pos) {
                return category == MobCategory.MONSTER;
            }
        };
        var zombie = EntityType.ZOMBIE.create(level);
        zombie.setPos(Vec3.atBottomCenterOf(test.absolutePos(BlockPos.ZERO)));
        var population = Collections.<Entity>nCopies(80, zombie);

        int hostile = MobCategory.MONSTER.getMaxInstancesPerChunk();
        int friendly = MobCategory.CREATURE.getMaxInstancesPerChunk();
        try {
            test.assertTrue(run(source, "spawn tracking start") == 1
                            && run(source, "spawn rates monster 2") == 1,
                    "Could not begin natural spawn tracking with two configured rounds");

            var capped = NaturalSpawner.createState(289, population,
                    (pos, consumer) -> consumer.accept(chunk), localCaps);
            NaturalSpawner.spawnForChunk(level, chunk, capped, true, true, true);

            test.assertTrue(run(source, "spawn mobcaps set " + hostile * 2) == 1
                            && MobCategory.MONSTER.getMaxInstancesPerChunk() == hostile * 2
                            && MobCategory.CREATURE.getMaxInstancesPerChunk() == friendly * 2,
                    "The native mobcaps did not scale when set by command");
            var raised = NaturalSpawner.createState(289, population,
                    (pos, consumer) -> consumer.accept(chunk), localCaps);
            NaturalSpawner.spawnForChunk(level, chunk, raised, true, true, true);

            run(source, "spawn rates monster 0");
            NaturalSpawner.spawnForChunk(level, chunk, raised, true, true, true);
            test.assertTrue(run(source, "spawn tracking stop") == 1
                            && output.has("0 successful, 2 empty, 2 blocked by mob caps"),
                    "Tracking did not observe the blocked rounds, raised cap and zero-round setting");

            run(source, "spawn rates reset");
            test.assertTrue(SpawnControls.rounds(MobCategory.MONSTER) == 1, "Reset did not restore one round");

            HopperCounter.getCounter(DyeColor.RED).add(server, new ItemStack(Items.STICK, 5));
            HopperCounter.getCounter(DyeColor.WHITE).add(server, new ItemStack(Items.STICK, 3));
            test.assertTrue(run(source, "spawn test 10 red") == 1 && server.tickRateManager().isSprinting()
                            && SpawnTracking.isActive(server) && HopperCounter.getCounter(DyeColor.RED).getTotalItems() == 0
                            && HopperCounter.getCounter(DyeColor.WHITE).getTotalItems() == 3,
                    "The spawn test did not sprint, start tracking and reset just the selected counter");
        } finally {
            server.tickRateManager().stopSprinting();
            HopperCounter.getCounter(DyeColor.RED).reset(server);
            HopperCounter.getCounter(DyeColor.WHITE).reset(server);
            SpawnTracking.clear();
            SpawnControls.clear();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "spawn_collision")
    public static void skipsOnlyProvenClearSpawnSpace(GameTestHelper test) {
        var level = test.getLevel();
        var chunk = new ChunkPos(test.absolutePos(BlockPos.ZERO));
        BlockPos at = new BlockPos(chunk.getMinBlockX() + 8, 244, chunk.getMinBlockZ() + 8);
        var box = EntityType.COW.getSpawnAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        var originalGround = level.getBlockState(at.below());
        var originalBody = level.getBlockState(at);
        try {
            level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            test.assertTrue(NaturalSpawnCollision.canSkipBlockScan(level, box) && level.noCollision(box),
                    "The fast path should accept a clear box touching a full floor block");
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            test.assertTrue(!NaturalSpawnCollision.canSkipBlockScan(level, box) && !level.noCollision(box),
                    "The fast path would bypass a solid block");
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.below(), Blocks.OAK_FENCE.defaultBlockState());
            test.assertTrue(!NaturalSpawnCollision.canSkipBlockScan(level, box) && !level.noCollision(box),
                    "The fast path would bypass a fence extending above the floor");
            test.assertTrue(!NaturalSpawnCollision.canSkipBlockScan(level, box.move(7.5, 0, 0)),
                    "The fast path accepted a box spanning multiple chunk sections");
        } finally {
            level.setBlockAndUpdate(at.below(), originalGround);
            level.setBlockAndUpdate(at, originalBody);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "mock_natural_spawns")
    public static void recordsMockedAndRealNaturalSpawns(GameTestHelper test) throws CommandSyntaxException {
        var level = test.getLevel();
        var server = level.getServer();
        var chunk = new ChunkPos(test.absolutePos(new BlockPos(1, 1, 1)));
        BlockPos center = new BlockPos(chunk.getMinBlockX() + 8, 68, chunk.getMinBlockZ() + 8);
        BlockPos from = center.offset(-8, -1, -8);
        BlockPos to = center.offset(7, 2, 7);
        var bounds = BoundingBox.fromCorners(from, to);
        for (BlockPos pos : BlockPos.betweenClosed(from, center.offset(7, -1, 7))) {
            level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
        }

        var player = viewer(test, "SpawnObserver");
        player.moveTo(Vec3.atBottomCenterOf(center.east(42)));
        level.addNewPlayer(player);
        var wire = (CaptureConnection) player.connection;
        var cowEntry = new MobSpawnSettings.SpawnerData(EntityType.COW, 1, 1, 1);
        Consumer<LevelEvent.PotentialSpawns> cows = event -> {
            if (event.getLevel() == level && event.getMobCategory() == MobCategory.CREATURE
                    && bounds.isInside(event.getPos())) {
                List.copyOf(event.getSpawnerDataList()).forEach(event::removeSpawnerData);
                event.addSpawnerData(cowEntry);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, cows);
        var output = new CommandOutput();
        var source = server.createCommandSourceStack().withSource(output);
        boolean previous = CarpetSettings.lagFreeSpawning.value();
        try {
            String area = from.getX() + " " + from.getY() + " " + from.getZ() + " "
                    + to.getX() + " " + to.getY() + " " + to.getZ();
            test.assertTrue(run(source, "spawn tracking start " + area) == 1, "Bounded spawn tracking did not start");
            run(source, "spawn mocking true");
            for (int attempt = 0; attempt < 4; attempt++) {
                NaturalSpawner.spawnCategoryForPosition(MobCategory.CREATURE, level, center);
            }
            run(source, "spawn tracking");
            test.assertTrue(level.getEntities(EntityType.COW, entity -> bounds.isInside(entity.blockPosition())).isEmpty()
                            && output.lines.stream().anyMatch(line -> line.matches(".*0 spawned, [1-9][0-9]* simulated.*")),
                    "The natural spawn path did not record simulated cows without inserting them");

            run(source, "spawn mocking false");
            test.assertTrue(run(source, "carpet lagFreeSpawning true") > 0
                            && CarpetSettings.lagFreeSpawning.value(),
                    "The natural spawn optimization rule could not be enabled");
            for (int attempt = 0; attempt < 4; attempt++) {
                NaturalSpawner.spawnCategoryForPosition(MobCategory.CREATURE, level, center);
            }
            test.assertTrue(!level.getEntities(EntityType.COW, entity -> bounds.isInside(entity.blockPosition())).isEmpty(),
                    "Turning off mocking did not restore real natural spawns");
            output.lines.clear();
            run(source, "spawn tracking creature");
            test.assertTrue(output.has("Recent ") && output.lines.size() > 1, "No recent spawn positions were reported");
        } finally {
            CarpetSettings.lagFreeSpawning.applyForSession(previous);
            NeoForge.EVENT_BUS.unregister(cows);
            SpawnTracking.clear();
            SpawnControls.clear();
            level.getEntities(EntityType.COW, entity -> bounds.isInside(entity.blockPosition())).forEach(Entity::discard);
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            wire.close();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "pathfinding_log")
    public static void pathfindingLogUsesTheRealNavigator(GameTestHelper test) throws CommandSyntaxException {
        var level = test.getLevel();
        var chunk = new ChunkPos(test.absolutePos(new BlockPos(1, 1, 1)));
        BlockPos start = new BlockPos(chunk.getMinBlockX() + 4, 68, chunk.getMinBlockZ() + 8);
        for (BlockPos floor : BlockPos.betweenClosed(start.offset(-2, -1, -2), start.offset(8, -1, 2))) {
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        }
        var player = viewer(test, "PathObserver");
        player.moveTo(Vec3.atBottomCenterOf(start.south(3)));
        level.addNewPlayer(player);
        var wire = (CaptureConnection) player.connection;
        var mob = EntityType.ZOMBIE.create(level);
        mob.moveTo(Vec3.atBottomCenterOf(start));
        mob.setOnGround(true);
        level.addFreshEntity(mob);
        var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();

        try {
            test.assertTrue(suggestions(source, "log path").contains("pathfinding"), "Pathfinding did not complete");
            run(source, "log pathfinding 100000");
            mob.getNavigation().createPath(start.east(3), 0);
            test.assertTrue(wire.packets.stream().noneMatch(ClientboundLevelParticlesPacket.class::isInstance),
                    "A search below the subscriber's threshold emitted a particle");

            run(source, "log pathfinding 0");
            var path = mob.getNavigation().createPath(start.east(5), 0);
            test.assertTrue(path != null && path.canReach()
                            && wire.packets.stream().filter(ClientboundLevelParticlesPacket.class::isInstance)
                                    .map(ClientboundLevelParticlesPacket.class::cast)
                                    .anyMatch(packet -> packet.getParticle().getType() == ParticleTypes.DUST),
                    "A real path search did not send vanilla visualization particles");
            run(source, "log pathfinding clear");
            test.assertTrue(!MetricsHud.isSubscribed(player, MetricsHud.Kind.PATHFINDING),
                    "Pathfinding did not unsubscribe");
        } finally {
            MetricsHud.clearPlayer(player);
            mob.discard();
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            wire.close();
        }
        test.succeed();
    }

    private static int run(CommandSourceStack source, String command) throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(command, source);
    }

    private static List<String> suggestions(CommandSourceStack source, String input) {
        var dispatcher = source.getServer().getCommands().getDispatcher();
        return dispatcher.getCompletionSuggestions(dispatcher.parse(input, source)).join().getList().stream()
                .map(Suggestion::getText).toList();
    }

    private static ServerPlayer viewer(GameTestHelper test, String name) {
        var level = test.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name),
                ClientInformation.createDefault());
        player.connection = new CaptureConnection(player);
        return player;
    }

    @SuppressWarnings("unchecked")
    private static void addTrackingViewer(Entity entity, CaptureConnection wire) throws ReflectiveOperationException {
        var field = ChunkMap.class.getDeclaredField("entityMap");
        field.setAccessible(true);
        var level = (net.minecraft.server.level.ServerLevel) entity.level();
        var tracking = ((Map<?, ?>) field.get(level.getChunkSource().chunkMap)).get(entity.getId());
        var viewers = tracking.getClass().getDeclaredField("seenBy");
        viewers.setAccessible(true);
        ((Set<ServerPlayerConnection>) viewers.get(tracking)).add(wire);
    }

    private static final class CommandOutput implements CommandSource {
        private final List<String> lines = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            lines.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        private boolean has(String text) {
            return lines.stream().anyMatch(line -> line.contains(text));
        }
    }

    private static final class CaptureConnection extends ServerGamePacketListenerImpl {
        private final List<Packet<?>> packets = new ArrayList<>();

        private CaptureConnection(ServerPlayer player) {
            super(player.server, createConnection(), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        private static Connection createConnection() {
            var connection = new Connection(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(new EmbeddedChannel());
            return connection;
        }

        @Override
        public void send(Packet<?> packet) {
            packets.add(packet);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            packets.add(packet);
        }

        private String latestLabel(Entity entity) {
            return packets.stream().filter(ClientboundSetEntityDataPacket.class::isInstance)
                    .map(ClientboundSetEntityDataPacket.class::cast).filter(packet -> packet.id() == entity.getId())
                    .reduce((first, last) -> last).stream().flatMap(packet -> packet.packedItems().stream())
                    .flatMap(value -> value.value() instanceof Optional<?> optional ? optional.stream() : Stream.empty())
                    .filter(Component.class::isInstance).map(Component.class::cast)
                    .map(Component::getString).findFirst().orElse("");
        }

        private void close() {
            ((EmbeddedChannel) getConnection().channel()).finishAndReleaseAll();
        }
    }
}
