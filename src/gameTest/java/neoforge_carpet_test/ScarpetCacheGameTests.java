package neoforge_carpet_test;

import com.google.common.cache.Cache;
import neoforge_carpet.script.ScarpetRuntime;
import neoforge_carpet.script.utils.ParticleParser;
import neoforge_carpet.script.value.BlockValue;
import neoforge_carpet.script.value.EntityValue;
import neoforge_carpet.script.value.NBTSerializableValue;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScarpetCacheGameTests {
    @GameTest(template = "hopper_counter", batch = "scarpet_cache")
    public static void parserCacheIsolation(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var nether = level.getServer().getLevel(Level.NETHER);
        test.assertTrue(nether != null && nether != level, "Need two dimensions");
        String spec = "minecraft:chest[facing=east]{nested:{count:7}}";
        var first = BlockValue.fromString(spec, level);
        first.getData().getCompound("nested").putInt("count", 99);
        var second = BlockValue.fromString(spec, nether);
        var third = BlockValue.fromString(spec, level);
        test.assertTrue(second.getWorld() == nether && third.getWorld() == level, "Stale level in block parser");
        test.assertTrue(second.getBlockState() == first.getBlockState()
                && second.getData().getCompound("nested").getInt("count") == 7
                && third.getData().getCompound("nested").getInt("count") == 7, "Block NBT leaked between evaluations");
        test.assertTrue(BlockValue.fromString("stone", level).getData() == null, "Missing NBT changed");
        NBTSerializableValue.parseItem("minecraft:stone", level.registryAccess());
        EntityValue.getEntitiesFromSelector(level.getServer().createCommandSourceStack(), "@s");
        ParticleParser.getEffect("minecraft:flame", level.registryAccess());
        var caches = java.util.List.of(cache(BlockValue.class, "bvCache"), cache(EntityValue.class, "selectorCache"),
                cache(NBTSerializableValue.class, "itemCache"), cache(ParticleParser.class, "particleCache"));
        test.assertTrue(caches.stream().allMatch(c -> c.size() > 0), "Parsers did not populate their caches");
        var clear = ScarpetRuntime.class.getDeclaredMethod("clearParserCaches");
        clear.setAccessible(true);
        clear.invoke(null);
        test.assertTrue(caches.stream().allMatch(c -> c.size() == 0), "Stale entries after cache reset");
        test.succeed();
    }

    private static Cache<?, ?> cache(Class<?> owner, String field) throws ReflectiveOperationException {
        var cache = owner.getDeclaredField(field);
        cache.setAccessible(true);
        return (Cache<?, ?>) cache.get(null);
    }
}
