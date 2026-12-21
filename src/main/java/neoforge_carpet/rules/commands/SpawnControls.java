package neoforge_carpet.rules.commands;

import net.minecraft.world.entity.MobCategory;

import java.util.Arrays;

// Session controls from Carpet's SpawnReporter (see NOTICE.md).
public final class SpawnControls {
    // Read on the server thread for every eligible chunk/category pair, twice for uncapped rounds.
    private static final int[] ROUNDS = new int[MobCategory.values().length];
    private static volatile CapScale capScale;
    private static boolean mocking;

    static {
        resetRates();
    }

    private SpawnControls() {
    }

    public static int rounds(MobCategory category) {
        return ROUNDS[category.ordinal()];
    }

    public static void setRounds(MobCategory category, int rounds) {
        ROUNDS[category.ordinal()] = rounds;
    }

    public static void resetRates() {
        Arrays.fill(ROUNDS, 1);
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
