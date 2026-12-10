package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * When the infinite-oil rule is switched off, replace every sentinel-infinite
 * oil chunk with a finite 8,192,000 mB reserve. Existing pumpjack holes keep
 * their own stored oilAmount; this only edits the chunk data read by new wells.
 */
public final class CreateDieselOilResetRules {
    private static final int FINITE_RESET_MB = 8_192_000;

    private CreateDieselOilResetRules() {
    }

    public static void register() {
        CarpetSettings.createDieselUndergroundOilInfinite.onChange(enabled -> {
            if (!enabled) {
                resetInfiniteChunks();
            }
        });
    }

    private static void resetInfiniteChunks() {
        if (!ModList.get().isLoaded("createdieselgenerators")) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            try {
                Class<?> dataClass = Class.forName(
                        "com.jesz.createdieselgenerators.world.OilChunksSavedData");
                Method load = dataClass.getMethod("load", ServerLevel.class);
                Method setChunkAmount = dataClass.getMethod(
                        "setChunkAmount", ChunkPos.class, int.class);
                Field chunksField = dataClass.getDeclaredField("chunks");
                chunksField.setAccessible(true);
                DieselOilInfinityData.get(server).clear();
                for (ServerLevel level : server.getAllLevels()) {
                    Object data = load.invoke(null, level);
                    @SuppressWarnings("unchecked")
                    Map<ChunkPos, Integer> chunks = (Map<ChunkPos, Integer>) chunksField.get(data);
                    for (Map.Entry<ChunkPos, Integer> entry : chunks.entrySet()) {
                        if (entry.getValue() == Integer.MAX_VALUE) {
                            setChunkAmount.invoke(data, entry.getKey(), FINITE_RESET_MB);
                        }
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Optional mod API changes must not break rule toggling.
            }
        });
    }
}
