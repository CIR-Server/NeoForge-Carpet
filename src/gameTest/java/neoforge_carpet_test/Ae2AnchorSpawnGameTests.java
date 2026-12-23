package neoforge_carpet_test;

import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.config.CarpetServerConfig;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.rules.commands.PerimeterMobEvents;
import neoforge_carpet.rules.compat.ae2.Ae2AnchorSpawning;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class Ae2AnchorSpawnGameTests {
    private static boolean denied(ServerLevel level, BlockPos pos, MobSpawnType reason) {
        var event = new SpawnPlacementCheck(EntityType.ENDERMAN, level, reason, pos, level.random, true);
        return NeoForge.EVENT_BUS.post(event).getResult() == SpawnPlacementCheck.Result.FAIL;
    }

    @GameTest(template = "hopper_counter", batch = "ae2_anchor_spawn")
    public static void spatialAnchorRuleMigratesBeforeConfigCorrection(GameTestHelper test) {
        // Exercise the registered spec against independent TOML data, never the live world.
        var spec = ModConfigs.getModConfigs(NeoForgeCarpet.MOD_ID).stream()
                .map(ModConfig::getSpec).filter(CarpetServerConfig.class::isInstance).findFirst().orElseThrow();
        String oldKey = "ae2SpatialAnchorNoSpawning";
        String key = "ae2SpatialAnchorLazyMobs";
        test.assertTrue(CarpetSettings.find(oldKey) == CarpetSettings.ae2SpatialAnchorLazyMobs,
                "legacy command blocks must resolve to the same rule");
        var config = new TomlParser().parse(oldKey + " = true");
        test.assertTrue(!spec.isCorrect(config), "old anchor key must trigger migration");
        spec.correct(config);
        var reloaded = new TomlParser().parse(new TomlWriter().writeToString(config));
        test.assertTrue(!reloaded.contains(oldKey) && Boolean.TRUE.equals(reloaded.get(key))
                && spec.isCorrect(reloaded), "anchor opt-in was not persisted across reload");
        reloaded.set(key, false);
        reloaded.set(oldKey, true);
        spec.correct(reloaded);
        test.assertTrue(!reloaded.contains(oldKey) && Boolean.FALSE.equals(reloaded.get(key)),
                "legacy true overrode explicit false");
        reloaded.remove(key);
        spec.correct(reloaded);
        test.assertTrue(Boolean.FALSE.equals(reloaded.get(key)), "fresh anchor setting was not opt-in");
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "ae2_anchor_spawn")
    public static void onlyLiveSpatialAnchorTicketsBlockNaturalSpawns(GameTestHelper test) throws Exception {
        ServerLevel level = test.getLevel();
        var server = level.getServer();
        var messages = new ArrayList<Component>();
        var source = server.createCommandSourceStack().withLevel(level).withSource(new CommandSource() {
            public boolean acceptsSuccess() { return true; }
            public boolean acceptsFailure() { return true; }
            public boolean shouldInformAdmins() { return false; }
            public void sendSystemMessage(Component message) { messages.add(message); }
        });
        var dispatcher = server.getCommands().getDispatcher();
        var rule = CarpetSettings.ae2SpatialAnchorLazyMobs;
        var ae2 = dispatcher.getRoot().getChild("carpet").getChild("ae2");
        test.assertTrue(!rule.defaultValue, "anchor spawn rule must be opt-in");
        if (!ModList.get().isLoaded("ae2")) {
            test.assertTrue(ae2 == null, "AE2 rules exposed without AE2");
            test.succeed();
            return;
        }
        test.assertTrue(ae2 != null && ae2.getChild("spatialAnchorLazyMobs") != null
                && ae2.getChild("spatialAnchorNoSpawning") == null
                && !ae2.getChild("generators").canUse(source.withPermission(2))
                && ae2.getChild("generators").canUse(source.withPermission(4)), "AE2 command tree or permission");
        // Use the installed mod's own ticket service, without making AE2 a build dependency.
        Class<?> service = Class.forName("appeng.server.services.ChunkLoadingService");
        Object loader = service.getMethod("getInstance").invoke(null);
        var force = service.getMethod("forceChunk", ServerLevel.class, BlockPos.class, ChunkPos.class);
        var release = service.getMethod("releaseChunk", ServerLevel.class, BlockPos.class, ChunkPos.class);
        // The GameTest arena itself uses /forceload. Keep the anchor fixture outside those tickets.
        var chunk = level.getChunkAt(test.absolutePos(new BlockPos(48 * 16 + 1, 1, 1)));
        ChunkPos pos = chunk.getPos();
        BlockPos edge = pos.getBlockAt(15, 64, 1);
        BlockPos first = pos.getBlockAt(1, 64, 1), second = first.above();
        int[] visits = {0};
        var observer = new LocalMobCapCalculator(level.getChunkSource().chunkMap) {
            @Override public boolean canSpawn(MobCategory group, ChunkPos at) {
                visits[0]++;
                return false;
            }
        };
        var state = NaturalSpawner.createState(289, List.of(), (key, consumer) -> consumer.accept(chunk), observer);
        boolean old = rule.value();
        var tickets = level.getChunkSource();
        try {
            rule.applyForSession(false);
            test.assertTrue((boolean) force.invoke(loader, level, first, pos), "AE2 force failed");
            NaturalSpawner.spawnForChunk(level, chunk, state, true, true, true);
            test.assertTrue(visits[0] > 0 && !denied(level, edge, MobSpawnType.NATURAL), "disabled rule interfered");
            test.assertTrue(dispatcher.execute("carpet ae2 spatialAnchorLazyMobs true", source) > 0 && rule.value(),
                    "AE2 rule command");
            String warning = CarpetLanguage.forSource(source).string("rules.ae2_anchor_ai_warning");
            test.assertTrue(messages.stream().anyMatch(m -> m.getString().equals(warning)
                    && m.getStyle().isBold() && m.getStyle().getColor() != null
                    && m.getStyle().getColor().getValue() == ChatFormatting.LIGHT_PURPLE.getColor()), "warning style");
            messages.clear();
            dispatcher.execute("carpet ae2 spatialAnchorLazyMobs", source);
            test.assertTrue(messages.stream().noneMatch(m -> m.getString().equals(warning)), "query warned");
            visits[0] = 0;
            NaturalSpawner.spawnForChunk(level, chunk, state, true, true, true);
            test.assertTrue(visits[0] == 0, "anchor chunk still ran the spawning pass, tickets "
                    + ((neoforge_carpet.script.access.ChunkTicketManagerInterface) tickets.chunkMap.getDistanceManager())
                    .getTicketsByPosition().get(pos.toLong()));
            test.assertTrue(denied(level, edge, MobSpawnType.NATURAL)
                    && !denied(level, edge.east(), MobSpawnType.NATURAL), "pack crossing a chunk boundary");
            test.assertTrue(PerimeterMobEvents.blocked(level, edge, EntityType.SHEEP, false, MobSpawnType.NATURAL),
                    "natural passive spawn ignored the rule");
            var nether = server.getLevel(Level.NETHER);
            if (nether != null) test.assertTrue(!Ae2AnchorSpawning.blocked(nether, pos.toLong()), "dimension leak");
            for (var type : List.of(MobSpawnType.SPAWNER, MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND,
                    MobSpawnType.STRUCTURE, MobSpawnType.BREEDING, MobSpawnType.CHUNK_GENERATION)) {
                test.assertTrue(!denied(level, edge, type), "non-natural spawn blocked: " + type);
            }
            checkAi(test, edge);
            checkPowerLoader(test, pos);
            AnchorTradeGameTests.checkVanillaTrade(test, first);
            tickets.addRegionTicket(TicketType.FORCED, pos, 2, pos, true);
            try {
                test.assertTrue(!denied(level, edge, MobSpawnType.NATURAL), "overlapping loader blocked");
            } finally {
                tickets.removeRegionTicket(TicketType.FORCED, pos, 2, pos, true);
            }
            test.assertTrue((boolean) force.invoke(loader, level, second, pos), "second AE2 owner");
            release.invoke(loader, level, first, pos);
            test.assertTrue(denied(level, edge, MobSpawnType.NATURAL), "overlapping ticket lost");
            release.invoke(loader, level, second, pos);
            test.assertTrue(!denied(level, edge, MobSpawnType.NATURAL), "other forced loader mistaken for AE2");
            NaturalSpawner.spawnForChunk(level, chunk, state, true, true, true);
            test.assertTrue(visits[0] > 0, "natural spawning did not resume after ticket release");
        } finally {
            rule.applyForSession(old);
            release.invoke(loader, level, first, pos);
            release.invoke(loader, level, second, pos);
        }
        test.succeed();
    }

    private static void checkAi(GameTestHelper test, BlockPos pos) throws Exception {
        ServerLevel level = test.getLevel();
        var rule = CarpetSettings.ae2SpatialAnchorLazyMobs;
        class ProbeZombie extends Zombie {
            int calls;
            ProbeZombie() { super(level); }
            @Override protected void customServerAiStep() { calls++; }
        }
        var zombie = new ProbeZombie();
        var wolf = new Wolf(EntityType.WOLF, level);
        var pig = new Pig(EntityType.PIG, level);
        var enderman = EntityType.ENDERMAN.create(level);
        for (var mob : List.of(zombie, wolf, pig, enderman)) mob.setPos(pos.getCenter());
        test.assertTrue(MobActivity.mode(wolf) == MobActivity.Mode.ANCHOR
                && MobActivity.mode(enderman) == MobActivity.Mode.ANCHOR
                && MobActivity.mode(pig) != MobActivity.Mode.ANCHOR, "neutral, hostile or passive classification");
        zombie.setDeltaMovement(0.14, 0, -0.23);
        zombie.setZza(1);
        zombie.setJumping(true);
        zombie.aiStep();
        ((MobActivity.Wakeable) zombie).carpet$wake(true);
        zombie.aiStep();
        test.assertTrue(zombie.calls == 0 && !zombie.isNoAi() && zombie.zza == 0
                && zombie.position().equals(pos.getCenter()), "anchor AI or residual movement");
        test.assertTrue(zombie.hurt(level.damageSources().cactus(), 1), "environmental damage fixture");
        zombie.aiStep();
        zombie.tickCount += 250;
        zombie.aiStep();
        test.assertTrue(zombie.calls == 2, "damage wake did not last");
        var profile = new GameProfile(UUID.randomUUID(), "AnchorTest");
        var player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        var constructor = CarpetPlayer.class.getDeclaredConstructor(ServerLevel.class, GameProfile.class, ClientInformation.class);
        constructor.setAccessible(true);
        var fake = constructor.newInstance(level, new GameProfile(UUID.randomUUID(), "AnchorBot"), ClientInformation.createDefault());
        for (var holder : List.of(player, fake)) {
            holder.setPos(pos.getCenter());
            level.players().add(holder);
            int calls = zombie.calls;
            try {
                zombie.aiStep();
                test.assertTrue(zombie.calls == calls + 1 && MobActivity.mode(wolf) != MobActivity.Mode.ANCHOR
                        && !denied(level, pos, MobSpawnType.NATURAL), "player or fake player did not release chunk");
            } finally {
                level.players().remove(holder);
            }
            zombie.aiStep();
            test.assertTrue(zombie.calls == calls + 1 && denied(level, pos, MobSpawnType.NATURAL),
                    "mob did not return to anchor-only mode");
        }
        rule.applyForSession(false);
        int calls = zombie.calls;
        zombie.aiStep();
        test.assertTrue(zombie.calls == calls + 1 && !zombie.isNoAi(), "rule disabled but mob stayed paused");
        rule.applyForSession(true);
    }

    private static void checkPowerLoader(GameTestHelper test, ChunkPos pos) throws Exception {
        if (!ModList.get().isLoaded("create_power_loader")) return;
        var field = Class.forName("com.hlysine.create_power_loader.content.ChunkLoadManager")
                .getDeclaredField("TICKET_CONTROLLER");
        field.setAccessible(true);
        TicketController power = (TicketController) field.get(null);
        var owner = pos.getBlockAt(7, 64, 7);
        var uuid = UUID.randomUUID();
        ServerLevel level = test.getLevel();
        var zombie = new Zombie(level);
        zombie.setPos(owner.getCenter());
        for (boolean moving : List.of(false, true)) {
            if (moving) power.forceChunk(level, uuid, pos.x, pos.z, true, true);
            else power.forceChunk(level, owner, pos.x, pos.z, true, true);
            try {
                test.assertTrue(!denied(level, owner, MobSpawnType.NATURAL)
                        && MobActivity.mode(zombie) != MobActivity.Mode.ANCHOR, "power loader overlap");
            } finally {
                if (moving) power.forceChunk(level, uuid, pos.x, pos.z, false, true);
                else power.forceChunk(level, owner, pos.x, pos.z, false, true);
            }
            test.assertTrue(denied(level, owner, MobSpawnType.NATURAL), "released power loader still active");
        }
    }
}
