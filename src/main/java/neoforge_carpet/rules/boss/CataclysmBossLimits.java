package neoforge_carpet.rules.boss;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import neoforge_carpet.NeoForgeCarpet;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.RestartType;

final class CataclysmBossLimits {
    private static final String CONFIG_HOLDER = "com.github.L_Ender.cataclysm.config.ConfigHolder";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final TypeToken<Map<String, Change>> SNAPSHOT_TYPE = new TypeToken<>() {};
    private static final Map<String, Double> MULTIPLIERS = Map.of(
            "damage_cap", 3.0, "dps_cap", 3.0, "range_cap", 2.0);

    private CataclysmBossLimits() {
    }

    static void update(boolean enabled) {
        if (!ModList.get().isLoaded("cataclysm")) {
            return;
        }
        Path backup = FMLPaths.CONFIGDIR.get().resolve("neoforge_carpet-cataclysm-boss-limits.json");
        if (!enabled && Files.notExists(backup)) {
            return;
        }
        try {
            ModConfigSpec spec = (ModConfigSpec) Class.forName(CONFIG_HOLDER).getField("COMMON_SPEC").get(null);
            int changed = update(spec, backup, enabled);
            if (changed > 0) {
                NeoForgeCarpet.LOGGER.info("Boss Guard {} {} Cataclysm boss limits",
                        enabled ? "applied" : "restored", changed);
            }
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError error) {
            NeoForgeCarpet.LOGGER.error("Boss Guard could not update Cataclysm's common config", error);
        }
    }

    static int update(ModConfigSpec spec, Path backup, boolean enabled) throws IOException {
        if (!spec.isLoaded()) {
            throw new IllegalStateException("Cataclysm's common config has not loaded");
        }
        Map<String, Change> previous = readBackup(backup);
        Map<String, Change> next = new LinkedHashMap<>();
        Map<DoubleValue, Change> updates = new LinkedHashMap<>();

        for (var limit : limits(spec).entrySet()) {
            DoubleValue value = limit.getKey();
            String path = String.join(".", value.getPath());
            double current = value.getRaw();
            Change saved = previous.get(path);
            boolean stillOverridden = saved != null && current == saved.applied();
            if (enabled) {
                double scaled = scaledDefault(value, limit.getValue());
                double original = stillOverridden ? saved.original() : current;
                if (original != scaled) {
                    next.put(path, new Change(original, scaled));
                }
                if (current != scaled) {
                    updates.put(value, new Change(current, scaled));
                }
            } else if (stillOverridden && value.getSpec().test(saved.original()) && current != saved.original()) {
                updates.put(value, new Change(current, saved.original()));
            }
        }

        // Write recovery data before saving anything into the other mod's config.
        if (enabled && !next.equals(previous) && !next.isEmpty()) {
            writeBackup(backup, next);
        }
        if (!updates.isEmpty()) {
            saveChanges(spec, updates);
        }
        if (!enabled || next.isEmpty()) {
            Files.deleteIfExists(backup);
        }
        return updates.size();
    }

    private static Map<DoubleValue, Double> limits(ModConfigSpec spec) {
        Map<DoubleValue, Double> limits = new LinkedHashMap<>();
        if (!(spec.getValues().get("mobs") instanceof UnmodifiableConfig mobs)) {
            throw new IllegalStateException("Cataclysm's common config is missing the mobs section");
        }
        for (Object section : mobs.valueMap().values()) {
            if (!(section instanceof UnmodifiableConfig mob)
                    || !(mob.get("cap_config") instanceof UnmodifiableConfig caps)) {
                continue;
            }
            MULTIPLIERS.forEach((key, multiplier) -> {
                if (caps.get(key) instanceof DoubleValue value && value.getSpec().restartType() == RestartType.NONE) {
                    limits.put(value, multiplier);
                }
            });
        }
        if (limits.isEmpty()) {
            throw new IllegalStateException("No reloadable Cataclysm boss limits found");
        }
        return limits;
    }

    private static double scaledDefault(DoubleValue value, double multiplier) {
        var range = value.getSpec().<Double>getRange();
        double scaled = value.getDefault() * multiplier;
        if (range != null && range.getMax() != null) {
            scaled = Math.min(scaled, range.getMax());
        }
        if (!Double.isFinite(scaled) || !value.getSpec().test(scaled)) {
            throw new IllegalStateException("Invalid scaled Cataclysm boss limit: " + value.getPath());
        }
        return scaled;
    }

    private static Map<String, Change> readBackup(Path backup) throws IOException {
        if (Files.notExists(backup)) {
            return Map.of();
        }
        try (var reader = Files.newBufferedReader(backup)) {
            Map<String, Change> saved = GSON.fromJson(reader, SNAPSHOT_TYPE);
            if (saved == null || saved.values().stream().anyMatch(change -> change == null
                    || !Double.isFinite(change.original()) || !Double.isFinite(change.applied()))) {
                throw new IOException("Invalid Cataclysm boss limit backup: " + backup);
            }
            return saved;
        }
    }

    private static void writeBackup(Path backup, Map<String, Change> saved) throws IOException {
        Path temp = Files.createTempFile(backup.getParent(), ".cataclysm-boss-limits-", ".json");
        try {
            Files.writeString(temp, GSON.toJson(saved) + "\n");
            try {
                Files.move(temp, backup, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, backup, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void saveChanges(ModConfigSpec spec, Map<DoubleValue, Change> changes) {
        try {
            changes.forEach((value, change) -> value.set(change.applied()));
            // FML posts Reloading on save. Cataclysm refreshes the fields that its boss combat reads.
            spec.save();
        } catch (RuntimeException error) {
            try {
                changes.forEach((value, change) -> {
                    if (value.getRaw() == change.applied()) {
                        value.set(change.original());
                    }
                });
                spec.save();
            } catch (RuntimeException rollbackError) {
                error.addSuppressed(rollbackError);
            }
            throw error;
        }
    }

    private record Change(double original, double applied) {
    }
}
