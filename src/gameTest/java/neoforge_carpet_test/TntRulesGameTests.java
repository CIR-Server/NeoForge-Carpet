package neoforge_carpet_test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import neoforge_carpet.rules.tnt.TntExplosionSources;
import neoforge_carpet.rules.tnt.TntRayCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TntRulesGameTests {
    @GameTest(template = "hopper_counter", batch = "tnt_ray_rules")
    public static void controlsRaySamplingWithCarpetRules(GameTestHelper test) throws CommandSyntaxException {
        var optimized = CarpetSettings.optimizedTNT;
        var range = CarpetSettings.tntRandomRange;
        test.assertTrue(!optimized.defaultValue && range.defaultValue == -1.0, "Unexpected TNT rule defaults");
        boolean previousOptimized = optimized.value();
        double previousRange = range.value();
        double startupRange = range.startupValue();
        ServerLevel level = test.getLevel();
        CommandSourceStack source = level.getServer().createCommandSourceStack().withSuppressedOutput();
        Vec3 center = explosionCenter(test);
        PrimedTnt tnt = new PrimedTnt(level, center.x, center.y, center.z, null);
        try {
            run(source, "carpet optimizedTNT false");
            run(source, "carpet tntRandomRange -1");
            test.assertTrue(run(source, "carpet tntRandomRange 0") == 0 && range.value() == -1.0,
                    "The command accepted a fixed sample with optimizedTNT disabled");
            Set<BlockPos> baseline = rayTrace(level, tnt, center, 17L);
            float nextVanillaRandom = level.random.nextFloat();

            test.assertTrue(run(source, "carpet optimizedTNT true") != 0 && optimized.value(),
                    "The command did not enable optimizedTNT");
            test.assertTrue(baseline.equals(rayTrace(level, tnt, center, 17L)),
                    "The cache changed the vanilla blast at the same RNG seed");
            test.assertTrue(nextVanillaRandom == level.random.nextFloat(), "The cache changed the RNG progression");
            test.assertTrue(run(source, "carpet tntRandomRange -0.5") == 0
                            && run(source, "carpet tntRandomRange NaN") == 0 && range.value() == -1.0,
                    "The command accepted an invalid TNT sample");

            test.assertTrue(run(source, "carpet setDefault tntRandomRange 0.5") != 0
                            && range.startupValue() == 0.5, "Could not persist the TNT sample");
            test.assertTrue(run(source, "carpet removeDefault tntRandomRange") != 0
                            && range.startupValue() == -1.0, "Could not remove the saved TNT sample");

            test.assertTrue(run(source, "carpet tntRandomRange 0") != 0 && range.value() == 0.0,
                    "The command did not set the fixed TNT sample");
            Set<BlockPos> minimum = rayTrace(level, tnt, center, 17L);
            test.assertTrue(!minimum.isEmpty() && minimum.equals(rayTrace(level, tnt, center, 31L)),
                    "A fixed sample still depends on the RNG seed");
            run(source, "carpet tntRandomRange 1");
            Set<BlockPos> maximum = rayTrace(level, tnt, center, 17L);
            test.assertTrue(maximum.size() > minimum.size() && maximum.containsAll(minimum),
                    "A stronger fixed sample did not extend the rays");

            run(source, "carpet optimizedTNT false");
            test.assertTrue(baseline.equals(rayTrace(level, tnt, center, 17L)),
                    "A saved sample affected the blast after optimizedTNT was disabled");
        } finally {
            if (range.startupValue() != startupRange) {
                range.apply(startupRange);
            }
            range.applyForSession(previousRange);
            optimized.applyForSession(previousOptimized);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "tnt_ray_cache")
    public static void reusesBlockAndFluidReadsWithinOneExplosion(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = BlockPos.containing(explosionCenter(test));
        AtomicInteger blockReads = new AtomicInteger();
        AtomicInteger fluidReads = new AtomicInteger();
        TntRayCache cache = new TntRayCache(-1.0, 4.0F);
        for (int ray = 0; ray < 10; ray++) {
            for (BlockPos position : new BlockPos[]{center, center.east()}) {
                cache.blockState(level, position, args -> {
                    blockReads.incrementAndGet();
                    return level.getBlockState(position);
                });
                cache.fluidState(level, position, args -> {
                    fluidReads.incrementAndGet();
                    return level.getFluidState(position);
                });
            }
        }
        test.assertTrue(blockReads.get() == 2 && fluidReads.get() == 2,
                "Repeated rays reread the same world position");
        level.setBlockAndUpdate(center, Blocks.WATER.defaultBlockState());
        try {
            TntRayCache next = new TntRayCache(-1.0, 4.0F);
            test.assertTrue(next.blockState(level, center, args -> level.getBlockState(center)).is(Blocks.WATER)
                            && !next.fluidState(level, center, args -> level.getFluidState(center)).isEmpty(),
                    "A new explosion reused stale block or fluid state");
        } finally {
            level.setBlockAndUpdate(center, Blocks.AIR.defaultBlockState());
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "tnt_neo_compat")
    public static void preservesNeoForgeEventsAndSkipsOverloadTnt(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Vec3 center = explosionCenter(test);
        PrimedTnt tnt = new PrimedTnt(level, center.x, center.y, center.z, null);
        var optimized = CarpetSettings.optimizedTNT;
        var range = CarpetSettings.tntRandomRange;
        var noBlockDamage = CarpetSettings.explosionNoBlockDamage;
        boolean previousOptimized = optimized.value();
        double previousRange = range.value();
        boolean previousNoBlockDamage = noBlockDamage.value();
        BlockPos glass = BlockPos.containing(center);
        var overload = BuiltInRegistries.ENTITY_TYPE
                .getOptional(ResourceLocation.fromNamespaceAndPath("ae2lt", "overload_tnt"));
        try {
            optimized.applyForSession(true);
            range.applyForSession(0.0);
            noBlockDamage.applyForSession(false);
            var starts = new AtomicInteger();
            var detonations = new AtomicInteger();
            Consumer<ExplosionEvent.Start> onStart = event -> {
                if (event.getExplosion().getDirectSourceEntity() == tnt) {
                    starts.incrementAndGet();
                }
            };
            Consumer<ExplosionEvent.Detonate> onDetonate = event -> {
                if (event.getExplosion().getDirectSourceEntity() == tnt) {
                    detonations.incrementAndGet();
                }
            };
            level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
            NeoForge.EVENT_BUS.addListener(ExplosionEvent.Start.class, onStart);
            NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, onDetonate);
            try {
                level.explode(tnt, center.x, center.y, center.z, 4.0F, Level.ExplosionInteraction.TNT);
            } finally {
                NeoForge.EVENT_BUS.unregister(onDetonate);
                NeoForge.EVENT_BUS.unregister(onStart);
            }
            test.assertTrue(starts.get() == 1 && detonations.get() == 1 && level.getBlockState(glass).isAir(),
                    "Optimized TNT changed the NeoForge event or terrain destruction path");

            assertRayRulesSkipped(test, EntityType.CREEPER.create(level), center);
            assertRayRulesSkipped(test, EntityType.FIREBALL.create(level), center);
            test.assertTrue(TntExplosionSources.supportsRayRules(EntityType.MARKER.create(level)),
                    "A test entity added by the common primed TNT tag was missed");
            var cart = EntityType.TNT_MINECART.create(level);
            test.assertTrue(EntityType.TNT_MINECART.is(TntExplosionSources.PRIMED_TNT)
                            && !TntExplosionSources.isDelayedTnt(cart),
                    "The TNT entity tag classified an unprimed minecart as active TNT");
            cart.primeFuse();
            test.assertTrue(TntExplosionSources.supportsRayRules(cart),
                    "A primed TNT minecart could not use the tagged TNT rules");
            BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("ae2:tiny_tnt_primed")).ifPresent(type ->
                    test.assertTrue(type.is(TntExplosionSources.PRIMED_TNT),
                            "AE2 Tiny TNT's primed entity was not included in the TNT tag"));
            if (overload.isPresent()) {
                Entity overloadTnt = overload.orElseThrow().create(level);
                test.assertTrue(TntExplosionSources.isDelayedTnt(overloadTnt), "Could not create AE2LT Overload TNT");
                assertRayRulesSkipped(test, overloadTnt, center);
            }
        } finally {
            level.setBlockAndUpdate(glass, Blocks.AIR.defaultBlockState());
            noBlockDamage.applyForSession(previousNoBlockDamage);
            range.applyForSession(previousRange);
            optimized.applyForSession(previousOptimized);
        }
        test.succeed();
    }

    private static void assertRayRulesSkipped(GameTestHelper test, Entity source, Vec3 center) {
        test.assertTrue(source != null && !TntExplosionSources.supportsRayRules(source),
                "Ray rules selected an unsupported source");
        CarpetSettings.optimizedTNT.applyForSession(false);
        Set<BlockPos> baseline = rayTrace(test.getLevel(), source, center, 17L);
        CarpetSettings.optimizedTNT.applyForSession(true);
        test.assertTrue(baseline.equals(rayTrace(test.getLevel(), source, center, 17L)),
                "Optimized TNT changed the blast of " + source.getType());
    }

    private static Vec3 explosionCenter(GameTestHelper test) {
        ChunkPos chunk = new ChunkPos(test.absolutePos(BlockPos.ZERO));
        return Vec3.atCenterOf(new BlockPos(chunk.getMiddleBlockX(), 100, chunk.getMiddleBlockZ()));
    }

    private static Set<BlockPos> rayTrace(ServerLevel level, Entity source, Vec3 center, long seed) {
        level.random.setSeed(seed);
        Explosion blast = new Explosion(level, source, center.x, center.y, center.z, 4.0F, false,
                Explosion.BlockInteraction.DESTROY);
        blast.explode();
        return Set.copyOf(blast.getToBlow());
    }

    private static int run(CommandSourceStack source, String input) throws CommandSyntaxException {
        return source.getServer().getCommands().getDispatcher().execute(input, source);
    }
}
