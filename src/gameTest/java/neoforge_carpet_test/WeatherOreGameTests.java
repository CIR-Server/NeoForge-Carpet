package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import neoforge_carpet.rules.compat.ThunderstormCreeperRules;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class WeatherOreGameTests {
    private static ServerPlayer player(ServerLevel level) {
        return new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "StormProbe"),
                ClientInformation.createDefault());
    }

    private static boolean spawn(ServerLevel level, BlockPos pos, MobSpawnType type, long seed) {
        Creeper creeper = EntityType.CREEPER.create(level);
        creeper.setPos(pos.getCenter());
        creeper.getRandom().setSeed(seed);
        NeoForge.EVENT_BUS.post(new FinalizeSpawnEvent(creeper, level, creeper.getX(), creeper.getY(), creeper.getZ(),
                level.getCurrentDifficultyAt(pos), type, null, null));
        return creeper.isPowered();
    }

    @GameTest(template = "hopper_counter", batch = "creeper_spawn")
    public static void naturalSpawnProbability(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 9, 1));
        var rule = CarpetSettings.thunderstormCreeperSpawn;
        boolean old = rule.value();
        float rain = level.getRainLevel(1), thunder = level.getThunderLevel(1);
        try {
            level.setRainLevel(1);
            level.setThunderLevel(1);
            rule.applyForSession(true);
            var seeds = new Random(729456);
            int hits = 0;
            long hit = 0;
            for (int n = 0; n < 512; n++) {
                long seed = seeds.nextLong();
                boolean expected = RandomSource.create(seed).nextInt(4) == 0;
                test.assertTrue(spawn(level, pos, MobSpawnType.NATURAL, seed) == expected, "Wrong roll " + n);
                if (expected) {
                    hits++;
                    hit = seed;
                }
            }
            test.assertTrue(hits > 0 && hits < 512, "Spawn probability was constant");
            System.out.println("[Weather] Charged natural spawns " + hits + "/512");
            test.assertTrue(!spawn(level, pos, MobSpawnType.SPAWN_EGG, hit), "Spawn egg affected");
            rule.applyForSession(false);
            test.assertTrue(!spawn(level, pos, MobSpawnType.NATURAL, hit), "Disabled rule charged creeper");
            rule.applyForSession(true);
            level.setThunderLevel(0);
            test.assertTrue(!spawn(level, pos, MobSpawnType.NATURAL, hit), "Ordinary rain charged creeper");
        } finally {
            rule.applyForSession(old);
            level.setRainLevel(rain);
            level.setThunderLevel(thunder);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "creeper_lightning")
    public static void weatherStrikeOnly(GameTestHelper test) {
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(3, 9, 1));
        BlockPos roof = pos.east(6).above(3);
        level.setBlock(roof, Blocks.STONE.defaultBlockState(), 3);
        test.runAfterDelay(12, () -> checkStrike(test, pos, roof));
    }

    private static void checkStrike(GameTestHelper test, BlockPos pos, BlockPos roof) {
        var level = test.getLevel();
        var player = player(level);
        player.setPos(pos.south(3).getCenter());
        var creeper = EntityType.CREEPER.create(level);
        creeper.setNoAi(true);
        creeper.setPos(pos.getCenter());
        var rule = CarpetSettings.thunderstormCreeperLightning;
        boolean old = rule.value(), boost = CarpetSettings.moreLightning.value();
        float rain = level.getRainLevel(1), thunder = level.getThunderLevel(1);
        BlockPos original = pos.east(24);
        List<BlockPos> strikes = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> record = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof LightningBolt bolt) {
                strikes.add(bolt.blockPosition());
                event.setCanceled(true);
            }
        };
        test.assertTrue(level.addFreshEntity(creeper), "Creeper rejected");
        level.players().add(player);
        NeoForge.EVENT_BUS.addListener(record);
        try {
            level.setRainLevel(1);
            level.setThunderLevel(1);
            rule.applyForSession(true);
            test.assertTrue(level.isRainingAt(pos) && level.isRainingAt(original), "Invalid weather fixture");
            var seeds = new Random(729456);
            long hit = 0;
            int hits = 0;
            for (int i = 0; i < 1000; i++) {
                long seed = seeds.nextLong();
                level.random.setSeed(seed);
                boolean expected = level.random.nextFloat() < 0.30F;
                level.random.setSeed(seed);
                var target = ThunderstormCreeperRules.naturalStrikeTarget(level, original);
                test.assertTrue(target.equals(expected ? pos : original), "Wrong lightning roll " + i);
                if (expected) {
                    hits++;
                    hit = seed;
                }
            }
            System.out.println("[Weather] Natural redirects " + hits + "/1000");
            creeper.setPos(roof.below(3).getCenter());
            level.random.setSeed(hit);
            test.assertTrue(ThunderstormCreeperRules.naturalStrikeTarget(level, original).equals(original), "Roof ignored");
            creeper.setPos(pos.getCenter());
            level.random.setSeed(hit);
            BlockPos far = pos.east(80);
            test.assertTrue(ThunderstormCreeperRules.naturalStrikeTarget(level, far).equals(far), "Out of range");
            level.setBlock(original.below(), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
            level.random.setSeed(hit);
            test.assertTrue(ThunderstormCreeperRules.naturalStrikeTarget(level, original).equals(original), "Rod bypassed");
            level.setBlock(original.below(), Blocks.AIR.defaultBlockState(), 3);
            rule.applyForSession(false);
            level.random.setSeed(hit);
            test.assertTrue(ThunderstormCreeperRules.naturalStrikeTarget(level, original).equals(original), "Disabled rule");
            rule.applyForSession(true);
            CarpetSettings.moreLightning.applyForSession(true);
            var nearby = level.getChunkAt(pos.east(32));
            RandomSource random = RandomSource.create(0);
            for (int seed = 0; seed < 300000 && !strikes.contains(pos); seed++) {
                random.setSeed(seed);
                if (random.nextInt(10000) == 0) {
                    level.random.setSeed(seed);
                    level.tickChunk(nearby, 0);
                }
            }
            test.assertTrue(strikes.contains(pos), "Weather strike never moved to creeper " + strikes);
            test.assertTrue(!creeper.isPowered(), "Canceled lightning must not charge creepers");
            for (int weather : List.of(1, 0)) {
                level.setRainLevel(weather);
                level.setThunderLevel(weather);
                strikes.clear();
                var source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
                level.getServer().getCommands().performPrefixedCommand(source, "summon minecraft:lightning_bolt "
                        + original.getX() + " " + original.getY() + " " + original.getZ());
                test.assertTrue(strikes.equals(List.of(original)) && !creeper.isPowered(), "Summon retargeted");
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(record);
            level.players().remove(player);
            creeper.discard();
            rule.applyForSession(old);
            CarpetSettings.moreLightning.applyForSession(boost);
            level.setRainLevel(rain);
            level.setThunderLevel(thunder);
            level.setBlock(roof, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(original.below(), Blocks.AIR.defaultBlockState(), 3);
        }
        test.succeed();
    }

    private static List<ItemStack> drop(GameTestHelper test, Block block, Entity breaker, ItemStack tool, ItemStack... input) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 2, 1));
        var drops = new ArrayList<ItemEntity>();
        for (var stack : input) drops.add(new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), stack.copy()));
        NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, pos, block.defaultBlockState(), null, drops, breaker, tool));
        return drops.stream().map(ItemEntity::getItem).toList();
    }

    @GameTest(template = "hopper_counter", batch = "ore_limit")
    public static void silkTouchKeepsOriginalOre(GameTestHelper test) {
        var rule = CarpetSettings.oreDropLimit;
        boolean old = rule.value();
        var level = test.getLevel();
        var player = player(level);
        var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var silk = new ItemStack(Items.DIAMOND_PICKAXE);
        silk.enchant(registry.getOrThrow(Enchantments.SILK_TOUCH), 1);
        var fortune = new ItemStack(Items.DIAMOND_PICKAXE);
        fortune.enchant(registry.getOrThrow(Enchantments.FORTUNE), 3);
        var original = new ItemStack(Items.DIAMOND_ORE, 4);
        var bonus = new ItemStack(Items.IRON_ORE, 3);
        var other = new ItemStack(Items.STICK, 7);
        try {
            rule.applyForSession(true);
            var result = drop(test, Blocks.DIAMOND_ORE, player, silk, bonus, other, original, original);
            test.assertTrue(result.size() == 2 && ItemStack.matches(result.get(0), other)
                    && ItemStack.matches(result.get(1), original.copyWithCount(1)), "Extra ores or lost unrelated drops");
            var redstone = new ItemStack(Items.REDSTONE, 27);
            test.assertTrue(ItemStack.matches(drop(test, Blocks.REDSTONE_ORE, player, fortune, redstone).getFirst(), redstone),
                    "Fortune drops truncated");
            test.assertTrue(drop(test, Blocks.IRON_ORE, player, fortune, new ItemStack(Items.RAW_IRON, 24)).getFirst().getCount() == 24,
                    "Raw ore truncated");
            test.assertTrue(drop(test, Blocks.DIAMOND_ORE, player, fortune, original).getFirst().getCount() == 4, "Non-silk break");
            test.assertTrue(drop(test, Blocks.DIAMOND_ORE, null, silk, original).getFirst().getCount() == 4, "Non-player break");
            test.assertTrue(drop(test, Blocks.STONE, player, silk, bonus).getFirst().getCount() == 3, "Non-ore break");
            test.assertTrue(drop(test, Blocks.DIAMOND_ORE, player, silk).isEmpty(), "Synthesized loot");
            if (ModList.get().isLoaded("apothic_enchanting")) {
                var boon = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                        .getHolder(ResourceLocation.parse("apothic_enchanting:boon_of_the_earth")).orElseThrow();
                silk.enchant(boon, 6);
                player.getAttribute(Attributes.LUCK).setBaseValue(500);
                var highLuck = drop(test, Blocks.DIAMOND_ORE, player, silk, bonus, original, original);
                test.assertTrue(highLuck.size() == 1 && ItemStack.matches(highLuck.getFirst(), original.copyWithCount(1)),
                        "Bonus ore passed through with Boon and luck");
                System.out.println("[Ore] Silk Touch + Boon VI + luck 500, mixed ore drops capped at one");
            }
            // Use the real loot table and spawn path. Inject bonus ore just before the final rule runs.
            var pos = test.absolutePos(new BlockPos(4, 5, 1));
            var area = new AABB(pos).inflate(0.5);
            var extras = new java.util.concurrent.atomic.AtomicBoolean();
            Consumer<BlockDropsEvent> modifier = event -> {
                if (event.getBreaker() != player || !event.getPos().equals(pos)) return;
                extras.set(true);
                event.getDrops().addFirst(new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), bonus.copy()));
                event.getDrops().add(new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), original.copy()));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOW, modifier);
            try {
                Block.dropResources(Blocks.DIAMOND_ORE.defaultBlockState(), level, pos, null, player, silk);
                var ground = level.getEntitiesOfClass(ItemEntity.class, area);
                test.assertTrue(extras.get() && ground.size() == 1
                        && ItemStack.matches(ground.getFirst().getItem(), original.copyWithCount(1)),
                        "Expected one original ore entity on the ground");
                System.out.println("[Ore] Real loot and spawned entity count verified");
            } finally {
                NeoForge.EVENT_BUS.unregister(modifier);
                level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
            }
            rule.applyForSession(false);
            test.assertTrue(drop(test, Blocks.DIAMOND_ORE, player, silk, original).getFirst().getCount() == 4, "Disabled rule");
        } finally {
            rule.applyForSession(old);
        }
        test.succeed();
    }
}
