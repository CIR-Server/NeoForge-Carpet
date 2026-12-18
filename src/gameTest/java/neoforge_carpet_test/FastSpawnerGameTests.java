package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.vehicle.MinecartSpawner;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FastSpawnerGameTests {
    @GameTest(template = "hopper_counter", batch = "fast_spawner")
    public static void onlyActiveBlockSpawnersAccelerate(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 1, 1));
        level.setBlockAndUpdate(pos, Blocks.SPAWNER.defaultBlockState());
        var spawner = ((SpawnerBlockEntity) level.getBlockEntity(pos)).getSpawner();
        var nearby = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SpawnerProbe"));
        nearby.setPos(pos.getCenter());
        var rule = CarpetSettings.fastSpawner;
        var previous = rule.value();
        try {
            rule.applyForSession("4x");
            spawner.serverTick(level, pos);
            test.assertTrue(delay(spawner) == 20, "Idle spawner ticked without a player");
            level.players().add(nearby);
            rule.applyForSession("false");
            spawner.serverTick(level, pos);
            test.assertTrue(delay(spawner) == 19, "Disabled rule changed vanilla countdown");
            var server = level.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "carpet fastSpawner 2x");
            spawner.serverTick(level, pos);
            test.assertTrue(delay(spawner) == 17, "2x countdown mismatch");
            rule.applyForSession("4x");
            spawner.serverTick(level, pos);
            test.assertTrue(delay(spawner) == 13, "4x countdown mismatch");
            for (int i = 0; i < 4; i++) spawner.serverTick(level, pos);
            var data = spawner.save(new CompoundTag());
            test.assertTrue(data.getShort("Delay") == 0 && data.getShort("MinSpawnDelay") == 200
                    && data.getShort("MaxSpawnDelay") == 800 && data.getShort("SpawnCount") == 4,
                    "Countdown underflow or permanent spawner configuration change");
            var cart = new MinecartSpawner(level, pos.getX(), pos.getY(), pos.getZ()).getSpawner();
            cart.serverTick(level, pos);
            test.assertTrue(delay(cart) == 19, "Minecart spawner was accelerated");
        } finally {
            level.players().remove(nearby);
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    private static int delay(BaseSpawner spawner) {
        return spawner.save(new CompoundTag()).getShort("Delay");
    }
}
