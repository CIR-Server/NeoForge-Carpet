package neoforge_carpet.metrics;

import com.sun.management.OperatingSystemMXBean;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.TimeUtil;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Locale;

// TPS and global mob cap calculations from Carpet: NeoForged (see NOTICE.md).
public final class ServerMetrics {
    private static final Component LEGACY_MOBCAPS_UNAVAILABLE = Component.literal("  --UNAVAILABLE--")
            .withStyle(ChatFormatting.GRAY);
    private static final int SPAWN_CHUNK_AREA = 17 * 17;
    private static final MobCategory[] CATEGORIES = MobCategory.values();

    private ServerMetrics() {
    }

    public static Component tps(MinecraftServer server) {
        double mspt = (double) server.getAverageTickTimeNanos() / TimeUtil.NANOSECONDS_PER_MILLISECOND;
        ServerTickRateManager tickRate = server.tickRateManager();
        double targetTickMillis = tickRate.millisecondsPerTick();
        double tickMillis = Math.max(tickRate.isSprinting() ? 0.0 : targetTickMillis, mspt);
        double tps = tickRate.isFrozen() || tickMillis == 0.0 ? 0.0 : 1000.0 / tickMillis;
        ChatFormatting color = tpsColor(mspt, targetTickMillis);
        return Component.literal("TPS ")
                .append(Component.literal(String.format(Locale.ROOT, "%.1f", tps)).withStyle(color))
                .append("  ·  MSPT ")
                .append(Component.literal(String.format(Locale.ROOT, "%.1f", mspt)).withStyle(color));
    }

    private static ChatFormatting tpsColor(double mspt, double targetTickMillis) {
        if (mspt >= targetTickMillis) {
            return ChatFormatting.LIGHT_PURPLE;
        }
        if (mspt >= 0.8 * targetTickMillis) {
            return ChatFormatting.RED;
        }
        if (mspt >= 0.6 * targetTickMillis) {
            return ChatFormatting.GOLD;
        }
        if (mspt >= 0.5 * targetTickMillis) {
            return ChatFormatting.YELLOW;
        }
        return ChatFormatting.GREEN;
    }

    record LoadSample(double cpu, long heapUsed, long heapMax) {
        private static final double GIBIBYTE = 1L << 30;

        static LoadSample read() {
            var os = ManagementFactory.getOperatingSystemMXBean();
            double cpu = os instanceof OperatingSystemMXBean process ? process.getProcessCpuLoad() : -1.0;
            var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            return new LoadSample(cpu, heap.getUsed(), heap.getMax());
        }

        Component format(CarpetLanguage language) {
            boolean cpuAvailable = Double.isFinite(cpu) && cpu >= 0.0;
            String cpuText = cpuAvailable ? String.format(Locale.ROOT, "%.1f%%", cpu * 100.0) : "—";
            double heapLoad = heapMax > 0 ? (double) heapUsed / heapMax : -1.0;
            String heapText = heapMax > 0
                    ? String.format(Locale.ROOT, "%.2f / %.2f GiB", heapUsed / GIBIBYTE, heapMax / GIBIBYTE)
                    : String.format(Locale.ROOT, "%.2f GiB", heapUsed / GIBIBYTE);
            return language.text("server_load.cpu")
                    .append(Component.literal(cpuText).withStyle(cpuColor(cpuAvailable ? cpu : -1.0)))
                    .append("  ·  ")
                    .append(language.text("server_load.heap"))
                    .append(Component.literal(heapText).withStyle(heapColor(heapLoad)));
        }

        private static ChatFormatting cpuColor(double load) {
            if (load < 0.0) {
                return ChatFormatting.GRAY;
            }
            if (load >= 0.90) {
                return ChatFormatting.LIGHT_PURPLE;
            }
            if (load >= 0.80) {
                return ChatFormatting.DARK_RED;
            }
            if (load >= 0.70) {
                return ChatFormatting.RED;
            }
            if (load >= 0.50) {
                return ChatFormatting.GOLD;
            }
            if (load >= 0.30) {
                return ChatFormatting.YELLOW;
            }
            return ChatFormatting.GREEN;
        }

        private static ChatFormatting heapColor(double load) {
            if (load < 0.0) {
                return ChatFormatting.GRAY;
            }
            return load >= 0.95 ? ChatFormatting.LIGHT_PURPLE : tpsColor(load, 1.0);
        }
    }

    public static List<Component> mobcaps(ServerLevel level, CarpetLanguage language) {
        return List.of(language.text("mobcaps.title", level.dimension().location().toString()),
                compactMobcaps(level, false, language));
    }

    static Component compactMobcaps(ServerLevel level, boolean legacy, CarpetLanguage language) {
        if (level == null) {
            return legacy ? LEGACY_MOBCAPS_UNAVAILABLE : language.text("mobcaps.unavailable");
        }
        NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
        if (state == null) {
            return legacy ? LEGACY_MOBCAPS_UNAVAILABLE : language.text("mobcaps.pending");
        }
        return legacy ? legacyMobcaps(state) : localizedMobcaps(state, language);
    }

    private static Component localizedMobcaps(NaturalSpawner.SpawnState state, CarpetLanguage language) {
        MutableComponent lines = Component.empty();
        String separator = language.string("mobcaps.separator");
        for (MobCategory category : CATEGORIES) {
            if (category == MobCategory.MISC) {
                continue;
            }
            if (!lines.getSiblings().isEmpty()) {
                lines.append(category == MobCategory.UNDERGROUND_WATER_CREATURE ? "\n" : separator);
            }
            String categoryName = language.string("mobcaps.name." + category.getName(), category.getName());
            MutableComponent pair = Component.empty();
            appendMobcap(pair, state, category, 0);
            lines.append(language.text("mobcaps.entry", categoryName, pair));
        }
        return lines;
    }

    // Preserve the compact sequence, missing counts and colors of Carpet's SpawnReporter.
    private static Component legacyMobcaps(NaturalSpawner.SpawnState state) {
        MutableComponent line = Component.empty();
        for (MobCategory category : CATEGORIES) {
            if (!line.getSiblings().isEmpty()) {
                line.append(Component.literal(",").withStyle(ChatFormatting.GRAY));
            }
            appendMobcap(line, state, category, -1);
        }
        return line;
    }

    private static void appendMobcap(MutableComponent line, NaturalSpawner.SpawnState state, MobCategory category,
                                     int missingCount) {
        int current = state.getMobCategoryCounts().getOrDefault(category, missingCount);
        int limit = state.getSpawnableChunkCount() * category.getMaxInstancesPerChunk() / SPAWN_CHUNK_AREA;
        line.append(Component.literal(current < 0 ? "-" : Integer.toString(current)).withStyle(mobcapLoadColor(current, limit)))
                .append(Component.literal("/").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(Integer.toString(limit)).withStyle(mobcapCategoryColor(category)));
    }

    private static ChatFormatting mobcapLoadColor(int current, int limit) {
        if (current < 0) {
            return ChatFormatting.GRAY;
        }
        if (current > limit) {
            return ChatFormatting.LIGHT_PURPLE;
        }
        if (current > 0.8 * limit) {
            return ChatFormatting.RED;
        }
        if (current > 0.5 * limit) {
            return ChatFormatting.YELLOW;
        }
        return ChatFormatting.DARK_GREEN;
    }

    private static ChatFormatting mobcapCategoryColor(MobCategory category) {
        return switch (category) {
            case MONSTER -> ChatFormatting.DARK_RED;
            case CREATURE -> ChatFormatting.DARK_GREEN;
            case AMBIENT -> ChatFormatting.DARK_GRAY;
            case WATER_CREATURE -> ChatFormatting.DARK_BLUE;
            case WATER_AMBIENT -> ChatFormatting.DARK_AQUA;
            default -> ChatFormatting.WHITE;
        };
    }

}
