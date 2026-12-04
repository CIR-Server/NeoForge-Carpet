package neoforge_carpet.rules.tnt;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

// World sampling cache adapted from Carpet's OptimizedExplosion. Its lifetime is one explosion.
public final class TntRayCache {
    private static final float FREE_RAY_ATTENUATION = 0.22500001F;

    private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>(64);
    private final float fixedSample;
    private long lastPosition;
    private Cell lastCell;

    public TntRayCache(double configuredRange, float radius) {
        float sample = (float) configuredRange;
        float strength = radius * (0.7F + sample * 0.6F);
        // Vanilla's float loop must still be able to reduce the strength at every step.
        fixedSample = sample >= 0.0F && Float.isFinite(strength) && strength - FREE_RAY_ATTENUATION < strength
                ? sample : -1.0F;
    }

    public float randomSample(float vanilla) {
        return fixedSample < 0.0F ? vanilla : fixedSample;
    }

    public BlockState blockState(Level level, BlockPos pos, Operation<BlockState> read) {
        Cell cell = cell(pos);
        if (cell.blockState == null) {
            cell.blockState = read.call(level, pos);
        }
        return cell.blockState;
    }

    public FluidState fluidState(Level level, BlockPos pos, Operation<FluidState> read) {
        Cell cell = cell(pos);
        if (cell.fluidState == null) {
            cell.fluidState = read.call(level, pos);
        }
        return cell.fluidState;
    }

    private Cell cell(BlockPos pos) {
        long key = pos.asLong();
        if (lastCell != null && lastPosition == key) {
            return lastCell;
        }
        lastPosition = key;
        lastCell = cells.computeIfAbsent(key, ignored -> new Cell());
        return lastCell;
    }

    private static final class Cell {
        private BlockState blockState;
        private FluidState fluidState;
    }
}
