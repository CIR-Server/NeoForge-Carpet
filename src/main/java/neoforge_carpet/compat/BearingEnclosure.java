package neoforge_carpet.compat;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** One bounded flood fill per installation. Empty space, fluids, crops and harvested blocks are permeable. */
public final class BearingEnclosure {
    public enum Result { OPEN, CLOSED, UNLOADED }
    private static final int LIMIT = 32768;
    private static final Direction[] SIDES = Direction.values();

    private BearingEnclosure() {}

    public static Result check(ServerLevel level, AABB sweep, BlockPos pivot, CompoundTag products) {
        AABB limit = sweep.inflate(5);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet seen = new LongOpenHashSet();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        queue.enqueue(pivot.asLong());
        seen.add(pivot.asLong());
        while (!queue.isEmpty()) {
            long key = queue.dequeueLong();
            pos.set(key);
            if (level.isOutsideBuildHeight(pos) || !limit.contains(pos.getX(), pos.getY(), pos.getZ())) return Result.OPEN;
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return Result.UNLOADED;
            var state = chunk.getBlockState(pos);
            if (!state.isAir() && state.isCollisionShapeFullBlock(level, pos)
                    && !products.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) {
                if (pos.equals(pivot)) return Result.OPEN;
                continue;
            }
            for (Direction side : SIDES) {
                long next = BlockPos.offset(key, side);
                if (seen.add(next)) queue.enqueue(next);
            }
            if (seen.size() > LIMIT) return Result.OPEN;
        }
        return Result.CLOSED;
    }
}
