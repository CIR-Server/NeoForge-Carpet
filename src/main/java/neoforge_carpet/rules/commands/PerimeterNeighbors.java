package neoforge_carpet.rules.commands;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

/** Each shared edge contributes a one-chunk ring around its endpoints.
 * There is no flood fill and a reduced-rate chunk cannot seed another ring. */
final class PerimeterNeighbors {
    private static final LongOpenHashSet full = new LongOpenHashSet();
    private static final Long2ObjectOpenHashMap<Band> border = new Long2ObjectOpenHashMap<>();

    static final class Band {
        private int edges;
    }

    static void clear() {
        full.clear();
        border.clear();
    }

    static Band band(LevelChunk chunk) {
        return border.isEmpty() || chunk.getLevel().dimension() != Level.OVERWORLD
                ? null : border.get(chunk.getPos().toLong());
    }

    static void mark(LevelChunk chunk, boolean active) {
        // Full perimeter decisions still belong to individual chunks in every dimension.
        if (chunk.getLevel().dimension() != Level.OVERWORLD) return;
        mark(chunk.getPos(), active);
    }

    static void mark(ChunkPos pos, boolean active) {
        if (!(active ? full.add(pos.toLong()) : full.remove(pos.toLong()))) return;
        int delta = active ? 1 : -1;
        edge(pos, pos.x + 1, pos.z, delta);
        edge(pos, pos.x - 1, pos.z, delta);
        edge(pos, pos.x, pos.z + 1, delta);
        edge(pos, pos.x, pos.z - 1, delta);
    }

    private static void edge(ChunkPos first, int x, int z, int delta) {
        if (!full.contains(ChunkPos.asLong(x, z))) return;
        surround(first.x, first.z, delta);
        surround(x, z, delta);
    }

    private static void surround(int x, int z, int delta) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx | dz) == 0) continue;
                long key = ChunkPos.asLong(x + dx, z + dz);
                Band band = border.get(key);
                if (band == null) {
                    band = new Band();
                    border.put(key, band);
                }
                band.edges += delta;
                if (band.edges == 0) border.remove(key);
            }
        }
    }
}
