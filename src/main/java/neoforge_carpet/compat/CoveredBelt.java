package neoforge_carpet.compat;

import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** A single check for the whole chain, including both end pulleys. */
public interface CoveredBelt {
    boolean carpet$blocksLooseItems();

    static boolean covered(BeltBlockEntity belt, ServerLevel level) {
        int length = belt.beltLength;
        var state = belt.getBlockState();
        if (length < 2 || !belt.isController() || belt.isVirtual()
                || state.getOptionalValue(BeltBlock.SLOPE).orElse(null) != BeltSlope.HORIZONTAL) return false;
        Direction facing = state.getValue(BeltBlock.HORIZONTAL_FACING);
        BlockPos.MutableBlockPos pos = belt.getBlockPos().mutable();
        for (int i = 0; i < length; i++, pos.move(facing)) {
            if (!level.isLoaded(pos)) return false;
            if (!(level.getBlockEntity(pos) instanceof BeltBlockEntity segment)
                    || segment.index != i || segment.beltLength != length
                    || !segment.getController().equals(belt.getBlockPos())
                    || segment.getBlockState().getOptionalValue(BeltBlock.SLOPE).orElse(null) != BeltSlope.HORIZONTAL) {
                return false;
            }
            pos.move(Direction.UP);
            // Collision shape rather than opacity: full glass qualifies, stairs and slabs don't.
            if (!level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) return false;
            pos.move(Direction.DOWN);
        }
        return true;
    }
}
