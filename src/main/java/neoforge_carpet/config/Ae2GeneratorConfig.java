package neoforge_carpet.config;

import neoforge_carpet.NeoForgeCarpet;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Persistent snapshots used by /carpet ae2 generators. */
public final class Ae2GeneratorConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue RESONANCE_SNAPSHOT_VALID;
    public static final ModConfigSpec.DoubleValue RESONANCE_RATE_SNAPSHOT;
    public static final ModConfigSpec.BooleanValue VIBRATION_SNAPSHOT_VALID;
    public static final ModConfigSpec.DoubleValue VIBRATION_BASE_SNAPSHOT;
    public static final ModConfigSpec.IntValue VIBRATION_MIN_SNAPSHOT;
    public static final ModConfigSpec.IntValue VIBRATION_MAX_SNAPSHOT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Internal AE2 generator snapshots. Do not edit by hand.").push("ae2");
        RESONANCE_SNAPSHOT_VALID = builder.define("resonanceSnapshotValid", false);
        RESONANCE_RATE_SNAPSHOT = builder.defineInRange("resonanceRateSnapshot", 20.0D, 0.0D, 1_000_000.0D);
        VIBRATION_SNAPSHOT_VALID = builder.define("vibrationSnapshotValid", false);
        VIBRATION_BASE_SNAPSHOT = builder.defineInRange("vibrationBaseSnapshot", 5.0D, 0.1D, 1000.0D);
        VIBRATION_MIN_SNAPSHOT = builder.defineInRange("vibrationMinSnapshot", 4, 0, 1000);
        VIBRATION_MAX_SNAPSHOT = builder.defineInRange("vibrationMaxSnapshot", 40, 1, 1000);
        builder.pop();
        SPEC = builder.build();
    }

    private Ae2GeneratorConfig() {
    }

    public static void save() {
        try {
            if (SPEC.isLoaded()) {
                SPEC.save();
            }
        } catch (RuntimeException exception) {
            NeoForgeCarpet.LOGGER.warn("Failed to save AE2 generator snapshots", exception);
        }
    }
}
