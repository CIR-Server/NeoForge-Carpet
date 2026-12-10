package neoforge_carpet.rules.compat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.lang.reflect.Method;

/** Reflection bridge to CDG's oil chunk saved data. */
public final class DieselOilChunks {
    public static final int HIGH_OIL_FALLBACK = 7_000_000;

    private DieselOilChunks() {
    }

    public static int highOilThreshold() {
        try {
            Class<?> config = Class.forName("com.jesz.createdieselgenerators.CDGConfig");
            Object normal = config.getField("OIL_CHUNK_THRESHOLD").get(null);
            Object infinite = config.getField("OIL_CHUNK_INFINITE_THRESHOLD").get(null);
            int normalValue = (int) normal.getClass().getMethod("get").invoke(normal);
            int infiniteValue = (int) infinite.getClass().getMethod("get").invoke(infinite);
            return (normalValue + infiniteValue) / 2;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return HIGH_OIL_FALLBACK;
        }
    }

    public static int amount(ServerLevel level, ChunkPos pos) {
        try {
            Class<?> data = Class.forName("com.jesz.createdieselgenerators.world.OilChunksSavedData");
            Method getter = data.getMethod("getChunkOilAmount", ServerLevel.class, ChunkPos.class);
            return (int) getter.invoke(null, level, pos);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }

    public static void setAmount(ServerLevel level, ChunkPos pos, int amount) {
        try {
            Class<?> data = Class.forName("com.jesz.createdieselgenerators.world.OilChunksSavedData");
            Method setter = data.getMethod("setChunkOilAmount", ServerLevel.class, ChunkPos.class, int.class);
            setter.invoke(null, level, pos, amount);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }
}
