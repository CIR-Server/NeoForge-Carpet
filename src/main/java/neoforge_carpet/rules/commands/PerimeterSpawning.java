package neoforge_carpet.rules.commands;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Server-thread state. Incomplete checks fail open and can be canceled in constant time. */
public final class PerimeterSpawning {
    private static final int FAILED_TICKS = 100;
    private static final int RETRY_TICKS = 1200;
    private static final int GROUPS = MobCategory.values().length;
    private static final LinkedHashSet<PerimeterScan> fullQueue = new LinkedHashSet<>();
    private static final LinkedHashSet<PerimeterScan> neighborQueue = new LinkedHashSet<>();
    private static int generation, neighborGeneration;
    private int revision = generation;
    private int neighborRevision = neighborGeneration;
    private long lastAttempt = Long.MIN_VALUE;
    private int failures;
    private boolean ordinary;
    private PerimeterScan check;
    // Null for normal scheduling. Each nonzero entry is the original spawn-proof
    // surface in one column as a one-based offset from the minimum build height.
    private short[] protectedSurfaces;
    private BlockPos pendingBreak;
    private long breakTick;
    private PerimeterNeighbors.Band band;
    private boolean checked;
    private byte[] rounds;

    public interface Access {
        PerimeterSpawning carpet$perimeter(boolean create);
    }

    public static void resetAll() {
        generation++;
        fullQueue.clear();
        unloaded.clear();
        PerimeterNeighbors.clear();
        resetNeighbors();
    }

    public static void resetNeighbors() {
        neighborGeneration++;
        neighborQueue.clear();
    }

    public static boolean allow(LevelChunk chunk, long now) {
        return allow(chunk, now, MobCategory.MONSTER);
    }

    // Only calls which have already passed both mob caps reach this point.
    public static boolean allow(LevelChunk chunk, long now, MobCategory category) {
        return ((Access) chunk).carpet$perimeter(true).begin(chunk, now, category);
    }

    private boolean begin(LevelChunk chunk, long now, MobCategory category) {
        if (revision != generation || now < lastAttempt) reset(chunk);
        if (protectedSurfaces != null) {
            if (now == lastAttempt) return true;
            if (now - lastAttempt < RETRY_TICKS) return false;
            lastAttempt = now;
            return true;
        }
        if (CarpetSettings.adjacentChunkOptimization.value() && chunk.getLevel().dimension() == Level.OVERWORLD) {
            var current = PerimeterNeighbors.band(chunk);
            if (current != band || neighborRevision != neighborGeneration) {
                invalidateNeighbor();
                band = current;
            }
            if (current != null) {
                if (!checked && check == null) enqueue(chunk, true);
                if (rounds != null) {
                    // Count eligible rounds per group. A gameTime % 5 gate would
                    // permanently skip some groups with a 400-tick spawn cycle.
                    int group = category.ordinal();
                    if (++rounds[group] < 5) return false;
                    rounds[group] = 0;
                }
            }
        }
        if (ordinary || now == lastAttempt) return true;
        lastAttempt = now;
        if (failures < FAILED_TICKS) failures++;
        if (failures == FAILED_TICKS && (check == null || check.adjacent)) enqueue(chunk, false);
        return true;
    }

    private void enqueue(LevelChunk chunk, boolean adjacent) {
        cancel();
        check = new PerimeterScan(chunk, adjacent);
        (adjacent ? neighborQueue : fullQueue).add(check);
    }

    private void cancel() {
        if (check == null) return;
        (check.adjacent ? neighborQueue : fullQueue).remove(check);
        check = null;
    }

    // Once at the end of the entire server tick, after every dimension has had
    // a chance to queue a full inspection. Never spend a second slice this tick.
    public static void runOneCheck() {
        var jobs = fullQueue.isEmpty() ? neighborQueue : fullQueue;
        if (jobs.isEmpty()) return;
        var scan = jobs.getFirst();
        var state = ((Access) scan.chunk).carpet$perimeter(false);
        if (state == null || state.check != scan) {
            jobs.removeFirst();
            return;
        }
        if (scan.adjacent && state.band != PerimeterNeighbors.band(scan.chunk)) {
            state.invalidateNeighbor();
            return;
        }
        var result = scan.step();
        if (result == PerimeterScan.Result.PENDING) return;
        state.cancel();
        if (scan.adjacent) {
            state.checked = true;
            if (result == PerimeterScan.Result.CLEAR) {
                state.rounds = new byte[GROUPS];
                java.util.Arrays.fill(state.rounds, (byte) Math.floorMod(scan.chunk.getPos().hashCode(), 5));
            }
        } else if (result == PerimeterScan.Result.CLEAR) {
            state.invalidateNeighbor();
            state.protectedSurfaces = scan.surfaces;
            PerimeterNeighbors.mark(scan.chunk, true);
        } else {
            state.ordinary = true;
        }
    }

    private void invalidateNeighbor() {
        if (check != null && check.adjacent) cancel();
        neighborRevision = neighborGeneration;
        band = null;
        checked = false;
        rounds = null;
    }

    static void guardChanged(ServerLevel level, int x, int z) {
        if (!CarpetSettings.adjacentChunkOptimization.value() || level.dimension() != Level.OVERWORLD) return;
        var chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) return;
        var state = ((Access) chunk).carpet$perimeter(false);
        if (state != null && state.band != null) state.invalidateNeighbor();
    }

    private void reset(LevelChunk chunk) {
        if (revision == generation && protectedSurfaces != null) PerimeterNeighbors.mark(chunk, false);
        revision = generation;
        cancel();
        invalidateNeighbor();
        lastAttempt = Long.MIN_VALUE;
        failures = 0;
        ordinary = false;
        protectedSurfaces = null;
        pendingBreak = null;
    }

    public static void spawned(ServerLevel level, ChunkAccess origin, Entity mob) {
        if (!(origin instanceof LevelChunk source)) return;
        success(source, level.getGameTime());
        var destination = mob.chunkPosition();
        if (!destination.equals(source.getPos())) {
            var actual = level.getChunkSource().getChunkNow(destination.x, destination.z);
            if (actual != null) success(actual, level.getGameTime());
        }
    }

    private static void success(LevelChunk chunk, long now) {
        var state = ((Access) chunk).carpet$perimeter(true);
        if (state.revision != generation) state.reset(chunk);
        if (state.protectedSurfaces != null) return;
        if (state.check != null && !state.check.adjacent) state.cancel();
        state.failures = 0;
        state.lastAttempt = now;
    }

    public static void register(IEventBus bus) {
        bus.addListener(PerimeterSpawning::onUnload);
        bus.addListener(PerimeterSpawning::onLoad);
        bus.addListener(EventPriority.LOWEST, PerimeterSpawning::playerBreaking);
        bus.addListener(EventPriority.LOWEST, PerimeterSpawning::playerPlaced);
        bus.addListener((ServerTickEvent.Post event) -> runOneCheck());
        PerimeterMobEvents.register(bus);
    }

    // A sleeping chunk cannot start any category until its probe. Do not even
    // build the per-category cap checks and callbacks in the intervening ticks.
    public static boolean coolingDown(LevelChunk chunk, long now) {
        var state = ((Access) chunk).carpet$perimeter(false);
        return state != null && state.revision == generation && state.protectedSurfaces != null
                && now > state.lastAttempt && now - state.lastAttempt < RETRY_TICKS;
    }

    public static boolean optimized(LevelChunk chunk) {
        var state = ((Access) chunk).carpet$perimeter(false);
        return state != null && state.revision == generation && state.protectedSurfaces != null;
    }

    // Retain at most 4 MiB of surface arrays per dimension. A cache miss uses
    // normal spawning until the chunk passes a fresh inspection.
    private static final int MAX_SLEEPING = 8192;
    private record Sleeping(long attempt, short[] surfaces) {}
    private static final Map<ResourceKey<Level>, Long2ObjectLinkedOpenHashMap<Sleeping>> unloaded = new HashMap<>();

    private static void onUnload(ChunkEvent.Unload event) {
        if (!(event.getChunk() instanceof LevelChunk chunk) || !(chunk.getLevel() instanceof ServerLevel level)) return;
        var state = ((Access) chunk).carpet$perimeter(false);
        if (state == null) return;
        state.cancel();
        if (state.revision != generation || state.protectedSurfaces == null) return;
        var saved = unloaded.computeIfAbsent(level.dimension(), key -> new Long2ObjectLinkedOpenHashMap<>());
        saved.putAndMoveToLast(chunk.getPos().toLong(), new Sleeping(state.lastAttempt, state.protectedSurfaces));
        if (saved.size() > MAX_SLEEPING) {
            long oldest = saved.firstLongKey();
            saved.removeFirst();
            if (level.dimension() == Level.OVERWORLD) PerimeterNeighbors.mark(new ChunkPos(oldest), false);
        }
    }

    private static void onLoad(ChunkEvent.Load event) {
        if (!(event.getChunk() instanceof LevelChunk chunk) || !(chunk.getLevel() instanceof ServerLevel level)) return;
        var saved = unloaded.get(level.dimension());
        if (saved == null) return;
        var entry = saved.remove(chunk.getPos().toLong());
        if (saved.isEmpty()) unloaded.remove(level.dimension());
        if (entry == null) return;
        if (event.isNewChunk()) {
            PerimeterNeighbors.mark(chunk, false);
            return;
        }
        var state = ((Access) chunk).carpet$perimeter(true);
        state.reset(chunk);
        state.protectedSurfaces = entry.surfaces();
        state.lastAttempt = entry.attempt();
        PerimeterNeighbors.mark(chunk, true);
    }

    private static PerimeterSpawning loaded(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : ((Access) chunk).carpet$perimeter(false);
    }

    // BreakEvent runs before vanilla removes the block. Wait for a successful
    // write at that same position so a denied break cannot wake a chunk.
    private static void playerBreaking(BlockEvent.BreakEvent event) {
        if (!CarpetSettings.perimeterSpawnOptimization.value() || event.getPlayer() instanceof FakePlayer
                || !(event.getLevel() instanceof ServerLevel level)) return;
        var state = loaded(level, event.getPos());
        if (state != null && state.protectedSurfaces != null) {
            state.pendingBreak = event.getPos().immutable();
            state.breakTick = level.getGameTime();
        }
    }

    private static void playerPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!CarpetSettings.perimeterSpawnOptimization.value() || !(event.getEntity() instanceof Player)
                || event.getEntity() instanceof FakePlayer || !(event.getLevel() instanceof ServerLevel level)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots()) placed(level, snapshot.getPos());
        } else {
            placed(level, event.getPos());
        }
    }

    private static void placed(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null && optimized(chunk)) ((Access) chunk).carpet$perimeter(false).reset(chunk);
    }

    public void blockChanged(LevelChunk chunk, BlockPos pos, BlockState previous, BlockState next) {
        if (revision != generation || ordinary || check != null || band != null) {
            // Redstone, fluid levels and other property-only changes must not
            // constantly restart scans of nearby machinery.
            if (revision == generation && previous.is(next.getBlock())
                    && !(previous.getBlock() instanceof net.minecraft.world.level.block.SlabBlock)) return;
            reset(chunk);
            return;
        }
        if (protectedSurfaces == null) return;
        if (pendingBreak != null && pos.equals(pendingBreak) && breakTick == chunk.getLevel().getGameTime()) {
            reset(chunk);
            return;
        }
        // Automation can change internal blocks, light levels and block properties.
        // Watch actual removals/replacements, never poll light or the heightmap again.
        if (previous.isAir() || previous.is(next.getBlock())) return;
        if (previous.getLightEmission(chunk, pos) > 0) {
            reset(chunk);
        } else if (protectedSurfaces != PerimeterScan.LIGHT_ONLY) {
            int column = (pos.getZ() & 15) * 16 + (pos.getX() & 15);
            if (protectedSurfaces[column] == pos.getY() - chunk.getMinBuildHeight() + 1) reset(chunk);
        }
    }

}
