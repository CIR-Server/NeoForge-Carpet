package neoforge_carpet.rules.commands;

import net.minecraft.world.entity.MobCategory;

import java.util.EnumMap;
import java.util.Map;

// Session controls from Carpet's SpawnReporter (see NOTICE.md).
public final class SpawnControls {
    private static final Map<MobCategory, Integer> ROUNDS = new EnumMap<>(MobCategory.class);
    private static volatile CapScale capScale;
    private static boolean mocking;

    private SpawnControls() {
    }

    public static int rounds(MobCategory category) {
        return ROUNDS.getOrDefault(category, 1);
    }

    public static void setRounds(MobCategory category, int rounds) {
        if (rounds == 1) {
            ROUNDS.remove(category);
        } else {
            ROUNDS.put(category, rounds);
        }
    }

    public static void resetRates() {
        ROUNDS.clear();
    }

    public static boolean isMocking() {
        return mocking;
    }

    public static void setMocking(boolean enabled) {
        mocking = enabled;
    }

    public static void setHostileCap(int cap) {
        CapScale scale = capScale;
        int baseline = scale == null ? MobCategory.MONSTER.getMaxInstancesPerChunk() : scale.baseline();
        capScale = cap == baseline ? null : new CapScale(baseline, cap);
    }

    public static int scaleCap(MobCategory category, int original) {
        CapScale scale = capScale;
        if (scale == null || original < 0) {
            return original;
        }
        if (category == MobCategory.MONSTER) {
            return scale.hostile();
        }
        return scale.baseline() <= 0 ? original
                : (int) Math.min(Integer.MAX_VALUE, (long) original * scale.hostile() / scale.baseline());
    }

    public static void clear() {
        resetRates();
        capScale = null;
        mocking = false;
    }

    private record CapScale(int baseline, int hostile) {
    }
}
