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
        stats.started++;
        stats.open++;
        if (entity instanceof Mob mob && mob.getSpawnType() != null) {
            stats.spawnTypes.merge(mob.getSpawnType(), 1L, Long::sum);
        } else {
            stats.unspecifiedSpawns++;
        }
        current.observations.put(entity.getId(), new Observation(dimension, stats, event.getLevel().getGameTime()));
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
        observation.stats.recordEnd(reason, Math.max(0, event.getLevel().getGameTime() - observation.started));
    }

    public static void markRemoval(Entity entity, Removal reason) {
        markObservation(entity, reason);
    }

    public static CrusherIntake markCrusherIntake(ItemEntity item) {
        Run current = markObservation(item, Removal.CREATE_CRUSHER);
        return current == null ? null : new CrusherIntake(current.id, item.level().dimension(), item.getType());
    }

    public static void markCrusherNoRecipe(CrusherIntake intake) {
        Run current = session;
        if (intake == null || current == null || !current.running || current.id != intake.sessionId
                || !current.server.isSameThread()) {
            return;
        }
        Stats stats = current.byDimension.get(intake.dimension).get(intake.entityType);
        Long recorded = stats.removals.get(Removal.CREATE_CRUSHER);
        if (recorded == null) {
            return;
        }
        if (recorded == 1L) {
            stats.removals.remove(Removal.CREATE_CRUSHER);
        } else {
            stats.removals.put(Removal.CREATE_CRUSHER, recorded - 1L);
        }
        stats.removals.merge(Removal.CREATE_CRUSHER_NO_RECIPE, 1L, Long::sum);
    }

    public record CrusherIntake(long sessionId, ResourceKey<Level> dimension, EntityType<?> entityType) {
    }

    private static Run markObservation(Entity entity, Removal reason) {
        Run current = active(entity.level());
        if (current != null) {
            Observation observation = current.observations.get(entity.getId());
            if (observation != null && observation.dimension.equals(entity.level().dimension())) {
                observation.reason = reason;
                return current;
            }
        }
        return null;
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

    static final class Stats {
        final EnumMap<MobSpawnType, Long> spawnTypes = new EnumMap<>(MobSpawnType.class);
        final EnumMap<Removal, Long> removals = new EnumMap<>(Removal.class);
        long started;
        long unspecifiedSpawns;
        long open;
        long ended;
        long lifetimeSamples;
        long minimumTicks = Long.MAX_VALUE;
        long maximumTicks;
        long totalTicks;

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
        final long started;
        Removal reason;

        private Observation(ResourceKey<Level> dimension, Stats stats, long started) {
            this.dimension = dimension;
            this.stats = stats;
            this.started = started;
        }
    }
}
