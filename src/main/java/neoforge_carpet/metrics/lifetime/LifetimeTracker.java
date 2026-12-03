package neoforge_carpet.metrics.lifetime;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/** Observes entities added during a manual server-side tracking session. */
public final class LifetimeTracker {
    private static final int MAX_ACTIVE = 65_536;
    private static Run session;
    private static long nextSessionId;

    private LifetimeTracker() {
    }

    public enum Removal {
        KILLED, DISCARDED, UNLOADED, DIMENSION_CHANGE, ITEM_EXPIRED, ITEM_MERGED,
        PLAYER_PICKUP, HOPPER, CREATE_BELT, CREATE_FUNNEL, CREATE_FAN, CREATE_CRUSHER, CREATE_CRUSHER_NO_RECIPE
    }

    static Run forServer(MinecraftServer server) {
        Run current = session;
        return current != null && current.server == server ? current : null;
    }

    static void start(MinecraftServer server) {
        session = new Run(server);
    }

    public static void permissionChanged(String permission) {
        Run current = session;
        if (permission.equals("false") && current != null && current.running) {
            current.stop();
        }
    }

    public static void clear(MinecraftServer server) {
        if (forServer(server) != null) {
            session = null;
        }
    }

    private static Run active(Level level) {
        Run current = session;
        return current != null && current.running && level instanceof ServerLevel serverLevel
                && serverLevel.getServer() == current.server && current.server.isSameThread() ? current : null;
    }

    public static void entityJoined(EntityJoinLevelEvent event) {
        Run current = active(event.getLevel());
        if (current == null || event.loadedFromDisk()) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof Mob || entity instanceof ItemEntity || entity instanceof ExperienceOrb
                || entity instanceof Boat || entity instanceof AbstractMinecart)) {
            return;
        }
        if (current.observations.containsKey(entity.getId())) {
            return;
        }
        if (current.observations.size() >= MAX_ACTIVE) {
            current.skipped++;
            return;
        }
        ResourceKey<Level> dimension = event.getLevel().dimension();
        Stats stats = current.byDimension.computeIfAbsent(dimension, unused -> new HashMap<>())
                .computeIfAbsent(entity.getType(), unused -> new Stats());
        MobSpawnType spawnType = entity instanceof Mob mob ? mob.getSpawnType() : null;
        SpawnSource source = entity instanceof ItemEntity || entity instanceof ExperienceOrb
                ? SpawnSource.forDrop(entity instanceof ExperienceOrb) : null;
        stats.recordStart(spawnType, source);
        Item item = entity instanceof ItemEntity dropped && !dropped.getItem().isEmpty()
                ? dropped.getItem().getItem() : null;
        Stats itemStats = null;
        if (item != null) {
            itemStats = current.itemsByDimension.computeIfAbsent(dimension, unused -> new HashMap<>())
                    .computeIfAbsent(item, unused -> new Stats());
            itemStats.recordStart(null, source);
        }
        current.observations.put(entity.getId(),
                new Observation(dimension, stats, item, itemStats, event.getLevel().getGameTime()));
    }

    public static void entityLeft(EntityLeaveLevelEvent event) {
        Run current = active(event.getLevel());
        if (current == null) {
            return;
        }
        Entity entity = event.getEntity();
        Observation observation = current.observations.get(entity.getId());
        if (observation == null || !observation.dimension.equals(event.getLevel().dimension())) {
            return;
        }
        current.observations.remove(entity.getId());
        Removal reason = observation.reason == null ? defaultRemoval(entity) : observation.reason;
        long age = Math.max(0, event.getLevel().getGameTime() - observation.started);
        observation.stats.recordEnd(reason, age);
        if (observation.itemStats != null) {
            observation.itemStats.recordEnd(reason, age);
        }
    }

    public static void markRemoval(Entity entity, Removal reason) {
        markObservation(entity, reason);
    }

    public static CrusherIntake markCrusherIntake(ItemEntity item) {
        Observation observation = markObservation(item, Removal.CREATE_CRUSHER);
        return observation == null ? null : new CrusherIntake(session.id, observation.dimension, observation.item);
    }

    public static void markCrusherNoRecipe(CrusherIntake intake) {
        Run current = session;
        if (intake == null || current == null || !current.running || current.id != intake.sessionId
                || !current.server.isSameThread()) {
            return;
        }
        current.byDimension.get(intake.dimension).get(EntityType.ITEM).recordCrusherNoRecipe();
        if (intake.item != null) {
            current.itemsByDimension.get(intake.dimension).get(intake.item).recordCrusherNoRecipe();
        }
    }

    public record CrusherIntake(long sessionId, ResourceKey<Level> dimension, Item item) {
    }

    private static Observation markObservation(Entity entity, Removal reason) {
        Run current = active(entity.level());
        if (current != null) {
            Observation observation = current.observations.get(entity.getId());
            if (observation != null && observation.dimension.equals(entity.level().dimension())) {
                observation.reason = reason;
                return observation;
            }
        }
        return null;
    }

    public static void structureChanged(Level level, boolean added) {
        Run current = active(level);
        if (current != null) {
            StructureChanges changes = current.structures.computeIfAbsent(level.dimension(), unused -> new StructureChanges());
            if (added) {
                changes.added++;
            } else {
                changes.removed++;
            }
        }
    }

    private static Removal defaultRemoval(Entity entity) {
        Entity.RemovalReason reason = entity.getRemovalReason();
        if (reason == null) {
            return Removal.UNLOADED;
        }
        return switch (reason) {
            case KILLED -> Removal.KILLED;
            case CHANGED_DIMENSION -> Removal.DIMENSION_CHANGE;
            case UNLOADED_TO_CHUNK, UNLOADED_WITH_PLAYER -> Removal.UNLOADED;
            case DISCARDED -> entity instanceof ItemEntity item && item.getAge() >= item.lifespan
                    ? Removal.ITEM_EXPIRED : Removal.DISCARDED;
        };
    }

    static final class Run {
        final long id = ++nextSessionId;
        final MinecraftServer server;
        final Map<ResourceKey<Level>, Map<EntityType<?>, Stats>> byDimension = new HashMap<>();
        final Map<ResourceKey<Level>, Map<Item, Stats>> itemsByDimension = new HashMap<>();
        final Map<ResourceKey<Level>, StructureChanges> structures = new HashMap<>();
        final Int2ObjectOpenHashMap<Observation> observations = new Int2ObjectOpenHashMap<>();
        final long startTick;
        final long startNanos = System.nanoTime();
        long stoppedTicks;
        long stoppedNanos;
        long skipped;
        boolean running = true;

        private Run(MinecraftServer server) {
            this.server = server;
            this.startTick = server.overworld().getGameTime();
        }

        void stop() {
            stoppedTicks = elapsedTicks();
            stoppedNanos = elapsedNanos();
            running = false;
            observations.clear();
            observations.trim();
        }

        long elapsedTicks() {
            return running ? Math.max(0, server.overworld().getGameTime() - startTick) : stoppedTicks;
        }

        long elapsedNanos() {
            return running ? Math.max(0, System.nanoTime() - startNanos) : stoppedNanos;
        }
    }

    static final class StructureChanges {
        long added;
        long removed;
    }

    static final class Stats {
        final EnumMap<MobSpawnType, Long> spawnTypes = new EnumMap<>(MobSpawnType.class);
        final EnumMap<SpawnSource, Long> sources = new EnumMap<>(SpawnSource.class);
        final EnumMap<Removal, Long> removals = new EnumMap<>(Removal.class);
        long started;
        long unspecifiedSpawns;
        long open;
        long ended;
        long lifetimeSamples;
        long minimumTicks = Long.MAX_VALUE;
        long maximumTicks;
        long totalTicks;


        void recordStart(MobSpawnType spawnType, SpawnSource source) {
            started++;
            open++;
            if (spawnType != null) {
                spawnTypes.merge(spawnType, 1L, Long::sum);
            } else if (source != null) {
                sources.merge(source, 1L, Long::sum);
            } else {
                unspecifiedSpawns++;
            }
        }

        void recordCrusherNoRecipe() {
            Long recorded = removals.get(Removal.CREATE_CRUSHER);
            if (recorded == null) {
                return;
            }
            if (recorded == 1L) {
                removals.remove(Removal.CREATE_CRUSHER);
            } else {
                removals.put(Removal.CREATE_CRUSHER, recorded - 1L);
            }
            removals.merge(Removal.CREATE_CRUSHER_NO_RECIPE, 1L, Long::sum);
        }

        void recordEnd(Removal reason, long ticks) {
            open--;
            ended++;
            removals.merge(reason, 1L, Long::sum);
            if (reason != Removal.UNLOADED) {
                lifetimeSamples++;
                minimumTicks = Math.min(minimumTicks, ticks);
                maximumTicks = Math.max(maximumTicks, ticks);
                totalTicks += ticks;
            }
        }
    }

    private static final class Observation {
        final ResourceKey<Level> dimension;
        final Stats stats;
        final Item item;
        final Stats itemStats;
        final long started;
        Removal reason;

        private Observation(ResourceKey<Level> dimension, Stats stats, Item item, Stats itemStats, long started) {
            this.dimension = dimension;
            this.stats = stats;
            this.item = item;
            this.itemStats = itemStats;
            this.started = started;
        }
    }
}
