package neoforge_carpet.rules.commands;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import neoforge_carpet.player.SablePlayerTracking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Only visited from the natural spawn pass. No search for or loading of nearby chunks. */
public final class FastTravelSpawning {
    private static final Map<ServerPlayer, Motion> players = new WeakHashMap<>();
    private static final Map<ServerLevel, FastTravelSpawning> worlds = new WeakHashMap<>();
    private final ArrayList<Motion> travelling = new ArrayList<>();
    private final ArrayList<Motion> ordinary = new ArrayList<>();
    private int tick = Integer.MIN_VALUE;
    private static int budgetTick;
    private static int columns;

    public interface Terrain {
        int carpet$terrain();
        void carpet$terrain(int value);
    }

    private static final int HIGH = -2, LOW = -1;
    private static final int MAX_COLUMNS = 256;

    public static void clear() {
        players.clear();
        worlds.clear();
    }

    public static boolean fast(double distanceSquared) {
        return distanceSquared >= 1.5 * 1.5;
    }

    public static boolean airborne(double y, boolean gliding, boolean flying, boolean riding) {
        return y >= 180 && (gliding || flying || riding);
    }

    public static final class Motion {
        double x, y, z;
        int lastTick = Integer.MIN_VALUE;
        int lastHigh = Integer.MIN_VALUE;
        boolean highFlight, paused;
        Object dimension;

        public void sample(ServerPlayer player, int now) {
            boolean continuous = dimension == player.level().dimension() && lastTick + 1 == now;
            double distance = continuous ? player.distanceToSqr(x, y, z) : 0;
            dimension = player.level().dimension();
            x = player.getX();
            y = player.getY();
            z = player.getZ();
            lastTick = now;
            // Speed wins even over mountains. Skip the flight checks and Sable reflection entirely.
            if (fast(distance)) {
                highFlight = false;
                paused = true;
                return;
            }
            boolean wasFlying = highFlight;
            boolean gliding = player.isFallFlying();
            boolean flying = player.isCreative() && player.getAbilities().flying;
            highFlight = airborne(y, gliding, flying,
                    y >= 180 && !gliding && !flying && SablePlayerTracking.onStructure(player));
            // A newly slow flyer needs one complete natural pass to observe high terrain.
            paused = highFlight && continuous && wasFlying && lastHigh != now - 1;
        }
    }

    private void update(ServerLevel level, int now) {
        tick = now;
        travelling.clear();
        ordinary.clear();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isRemoved()) continue;
            var state = players.computeIfAbsent(player, unused -> new Motion());
            state.sample(player, now);
            (state.paused || state.highFlight ? travelling : ordinary).add(state);
        }
    }

    public static boolean skip(ServerLevel level, LevelChunk chunk) {
        var data = worlds.computeIfAbsent(level, unused -> new FastTravelSpawning());
        int now = level.getServer().getTickCount();
        if (data.tick != now) data.update(level, now);
        return canSkip(data.travelling, data.ordinary, chunk, now);
    }

    // First see whether any travelling player covers this chunk. In a world with
    // a single flyer this avoids scanning everyone else for unrelated bases.
    public static boolean canSkip(ArrayList<Motion> travelling, ArrayList<Motion> ordinary, LevelChunk chunk, int now) {
        if (travelling.isEmpty()) return false;
        boolean covered = false, allow = false, tested = false, high = false;
        var pos = chunk.getPos();
        int x = pos.getMiddleBlockX(), z = pos.getMiddleBlockZ();
        for (int i = 0; i < travelling.size(); i++) {
            Motion player = travelling.get(i);
            double dx = player.x - x, dz = player.z - z;
            if (dx * dx + dz * dz >= 128 * 128) continue;
            covered = true;
            // Don't return early on overlap. Every slow flyer must see a mountain
            // even when another player has already allowed this chunk to spawn.
            if (player.highFlight) {
                if (!tested) {
                    high = highTerrain(chunk, now);
                    tested = true;
                }
                if (high) {
                    player.lastHigh = now;
                    player.paused = false;
                }
            }
            allow |= !player.paused;
        }
        if (!covered || allow) return false;
        for (int i = 0; i < ordinary.size(); i++) {
            Motion player = ordinary.get(i);
            double dx = player.x - x, dz = player.z - z;
            if (dx * dx + dz * dz < 128 * 128) return false;
        }
        return true;
    }

    // Most chunks need only a section index. Resolve the 112..127 boundary
    // section incrementally, allowing spawns until its height is known.
    public static boolean highTerrain(LevelChunk chunk, int tick) {
        Terrain cache = (Terrain) chunk;
        int next = cache.carpet$terrain();
        if (next < 0) return next == HIGH;
        if (next == 0) {
            int last = chunk.getHighestFilledSectionIndex();
            if (last < 0) {
                cache.carpet$terrain(LOW);
                return false;
            }
            int start = chunk.getSectionYFromSectionIndex(last) << 4;
            if (start > 120 || start + 15 <= 120) {
                cache.carpet$terrain(start > 120 ? HIGH : LOW);
                return start > 120;
            }
        }
        if (budgetTick != tick) {
            columns = 0;
            budgetTick = tick;
        }
        int end = Math.min(256, next + Math.min(32, MAX_COLUMNS - columns));
        while (next < end) {
            columns++;
            if (chunk.getHeight(Heightmap.Types.WORLD_SURFACE, next & 15, next >> 4) > 120) {
                cache.carpet$terrain(HIGH);
                return true;
            }
            next++;
        }
        cache.carpet$terrain(next == 256 ? LOW : next);
        return next < 256;
    }
}
