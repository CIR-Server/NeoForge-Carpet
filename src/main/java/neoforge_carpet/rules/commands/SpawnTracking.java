package neoforge_carpet.rules.commands;

import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Session reports and recent spawn locations follow Carpet's SpawnReporter.
public final class SpawnTracking {
    private static final int RECENT_LIMIT = 10;
    private static final int TICKS_PER_HOUR = 20 * 60 * 60;
    private static Session session;

    private SpawnTracking() {
    }

    public static boolean isActive(MinecraftServer server) {
        return session != null && session.server == server;
    }

    public static void start(ServerLevel level, BoundingBox area) {
        session = new Session(level.getServer(), level.dimension(), area);
    }

    public static void clear() {
        session = null;
    }

    public static CategoryStats forChunk(ServerLevel level, MobCategory category, ChunkPos chunk) {
        Session active = session;
        if (active == null || active.server != level.getServer()) {
            return null;
        }
        BoundingBox area = active.area;
        if (area != null && (!active.dimension.equals(level.dimension())
                || !area.intersects(chunk.getMinBlockX(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), chunk.getMaxBlockZ()))) {
            return null;
        }
        return active.stats(level.dimension(), category);
    }

    public static void record(ServerLevel level, MobCategory category, Entity entity, boolean mocked) {
        Session active = session;
        if (active == null || active.server != level.getServer()) {
            return;
        }
        BlockPos pos = entity.blockPosition();
        if (active.area == null || (active.dimension.equals(level.dimension()) && active.area.isInside(pos))) {
            active.stats(level.dimension(), category).record(entity.getType(), pos, mocked);
        }
    }

    public static String categoryName(CarpetLanguage language, MobCategory category) {
        return language.string("mobcaps.name." + category.getName(), category.getName());
    }

    public static List<Component> report(MinecraftServer server, CarpetLanguage language) {
        if (!isActive(server)) {
            return List.of(language.text("spawn_tracking.inactive"));
        }
        Session active = session;
        int elapsed = Math.max(0, server.getTickCount() - active.startTick);
        List<Component> lines = new ArrayList<>();
        lines.add(language.text("spawn_tracking.report", decimal(elapsed / 1200.0)));
        if (active.area != null) {
            BoundingBox area = active.area;
            var from = new BlockPos(area.minX(), area.minY(), area.minZ());
            var to = new BlockPos(area.maxX(), area.maxY(), area.maxZ());
            lines.add(language.text("spawn_tracking.area", active.dimension.location().toString(),
                    from.toShortString(), to.toShortString()));
        }
        if (active.dimensions.isEmpty()) {
            lines.add(language.text("spawn_tracking.no_activity"));
            return lines;
        }
        active.dimensions.forEach((dimension, categories) -> {
            lines.add(Component.literal(dimension.location().toString()).withStyle(ChatFormatting.AQUA));
            categories.forEach((category, stats) -> {
                lines.add(language.text("spawn_tracking.rounds", categoryName(language, category),
                        stats.successful, stats.empty, stats.capped));
                stats.types.entrySet().stream().sorted(Comparator
                                .<Map.Entry<EntityType<?>, Count>>comparingLong(entry -> entry.getValue().total()).reversed()
                                .thenComparing(entry -> BuiltInRegistries.ENTITY_TYPE.getKey(entry.getKey())))
                        .forEach(entry -> {
                            Count count = entry.getValue();
                            double hourly = (double) TICKS_PER_HOUR * count.total() / Math.max(1, elapsed);
                            lines.add(language.text("spawn_tracking.count", entry.getKey().getDescription(),
                                    count.real, count.mocked, decimal(hourly)));
                        });
            });
        });
        return lines;
    }

    public static List<Component> recent(ServerLevel level, MobCategory category, CarpetLanguage language) {
        if (!isActive(level.getServer())) {
            return List.of(language.text("spawn_tracking.inactive"));
        }
        var categories = session.dimensions.get(level.dimension());
        CategoryStats stats = categories == null ? null : categories.get(category);
        List<Component> lines = new ArrayList<>();
        lines.add(language.text("spawn_tracking.recent", categoryName(language, category),
                level.dimension().location().toString()));
        if (stats == null || stats.recent.isEmpty()) {
            lines.add(language.text("spawn_tracking.no_activity"));
            return lines;
        }
        stats.recent.forEach(spawn -> {
            BlockPos pos = spawn.pos();
            String coordinates = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            String teleport = "/execute in " + level.dimension().location() + " run tp @s " + coordinates;
            Component link = Component.literal(coordinates).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport)));
            lines.add(language.text(spawn.mocked() ? "spawn_tracking.recent_mocked" : "spawn_tracking.recent_real",
                    link, spawn.type().getDescription()));
        });
        return lines;
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static final class Session {
        private final MinecraftServer server;
        private final ResourceKey<Level> dimension;
        private final BoundingBox area;
        private final int startTick;
        private final Map<ResourceKey<Level>, Map<MobCategory, CategoryStats>> dimensions = new LinkedHashMap<>();

        private Session(MinecraftServer server, ResourceKey<Level> dimension, BoundingBox area) {
            this.server = server;
            this.dimension = dimension;
            this.area = area;
            this.startTick = server.getTickCount();
        }

        private CategoryStats stats(ResourceKey<Level> dimension, MobCategory category) {
            return dimensions.computeIfAbsent(dimension, key -> new EnumMap<>(MobCategory.class))
                    .computeIfAbsent(category, key -> new CategoryStats());
        }
    }

    public static final class CategoryStats {
        private final Map<EntityType<?>, Count> types = new HashMap<>();
        private final Deque<Sample> recent = new ArrayDeque<>();
        private long spawned;
        private long successful;
        private long empty;
        private long capped;

        private void record(EntityType<?> type, BlockPos pos, boolean mocked) {
            Count count = types.computeIfAbsent(type, key -> new Count());
            if (mocked) {
                count.mocked++;
            } else {
                count.real++;
            }
            spawned++;
            if (recent.size() == RECENT_LIMIT) {
                recent.removeLast();
            }
            recent.addFirst(new Sample(type, pos.immutable(), mocked));
        }

        public long spawnCount() {
            return spawned;
        }

        public void finishRound(long before) {
            if (spawned > before) {
                successful++;
            } else {
                empty++;
            }
        }

        public void blockedRounds(int rounds) {
            capped += rounds;
        }
    }

    private static final class Count {
        private long real;
        private long mocked;

        private long total() {
            return real + mocked;
        }
    }

    private record Sample(EntityType<?> type, BlockPos pos, boolean mocked) {
    }
}
