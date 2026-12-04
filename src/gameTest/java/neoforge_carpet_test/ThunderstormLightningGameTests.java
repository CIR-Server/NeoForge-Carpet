package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class ThunderstormLightningGameTests {
    @GameTest(template = "hopper_counter", batch = "more_lightning")
    public static void lightningBoostRequiresAThunderstormAndAPlayerNearby(GameTestHelper test) {
        var rule = CarpetSettings.moreLightning;
        boolean previous = rule.value();
        var level = test.getLevel();
        float rain = level.getRainLevel(1.0F);
        float thunder = level.getThunderLevel(1.0F);
        BlockPos here = test.absolutePos(new BlockPos(2, 2, 1));
        var near = level.getChunkAt(here.east(32));
        var far = level.getChunkAt(here.east(48));
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ThunderProbe"),
                ClientInformation.createDefault());
        player.setPos(here.getCenter());
        AtomicInteger attempts = new AtomicInteger();
        Consumer<EntityJoinLevelEvent> recorder = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof LightningBolt) {
                attempts.incrementAndGet();
                event.setCanceled(true);
            }
        };
        long seed = seedForBoostOnly();

        level.players().add(player);
        NeoForge.EVENT_BUS.addListener(recorder);
        try {
            level.setRainLevel(1.0F);
            level.setThunderLevel(1.0F);
            rule.apply(false);
            level.random.setSeed(seed);
            level.tickChunk(near, 0);
            test.assertTrue(attempts.get() == 0, "Default weather used the boosted lightning rate");

            rule.apply(true);
            level.random.setSeed(seed);
            level.tickChunk(far, 0);
            test.assertTrue(attempts.get() == 0, "Lightning chance increased outside the player's radius");

            level.random.setSeed(seed);
            level.tickChunk(near, 0);
            test.assertTrue(attempts.get() == 1, "Natural thunder did not try to spawn lightning in the nearby chunk");

            level.setThunderLevel(0.0F);
            level.random.setSeed(seed);
            level.tickChunk(near, 0);
            test.assertTrue(attempts.get() == 1, "The rule triggered lightning in ordinary rain");
        } finally {
            NeoForge.EVENT_BUS.unregister(recorder);
            level.players().remove(player);
            level.setRainLevel(rain);
            level.setThunderLevel(thunder);
            rule.apply(previous);
        }
        test.succeed();
    }

    private static long seedForBoostOnly() {
        RandomSource random = RandomSource.create(0L);
        for (long seed = 0; seed < 300_000; seed++) {
            random.setSeed(seed);
            if (random.nextInt(10_000) == 0) {
                random.setSeed(seed);
                if (random.nextInt(100_000) != 0) {
                    return seed;
                }
            }
        }
        throw new IllegalStateException("No deterministic boosted-only lightning roll found");
    }
}
