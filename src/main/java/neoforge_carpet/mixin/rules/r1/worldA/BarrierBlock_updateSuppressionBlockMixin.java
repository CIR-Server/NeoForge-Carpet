// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.NeighborUpdater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * updateSuppressionBlock: a barrier can be used to abort a neighbour-update cascade.
 *
 * <p>When an activator rail directly above a barrier becomes unpowered, the barrier schedules
 * itself, shortens the remaining chained-update budget of the level's
 * {@code CollectingNeighborUpdater} (which makes the cascade throw and stop), and on its scheduled
 * tick re-powers the rail while briefly emitting a downward signal so the rail re-powers without
 * re-entering a full update cascade. Rule value {@code -1} keeps vanilla behaviour.
 * The trigger applies to ordinary server-level blocks outside moving structures.</p>
 */
@Mixin(BarrierBlock.class)
public class BarrierBlock_updateSuppressionBlockMixin extends Block {

    @Unique
    private boolean carpet$shouldPower;

    protected BarrierBlock_updateSuppressionBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return this.carpet$shouldPower && direction == Direction.DOWN ? 15 : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   BlockPos fromPos, boolean notify) {
        int suppression = CarpetSettings.updateSuppressionBlock.value();
        if (suppression != -1 && level instanceof ServerLevel && fromPos.equals(pos.above())) {
            BlockState stateAbove = level.getBlockState(fromPos);
            if (stateAbove.is(Blocks.ACTIVATOR_RAIL) && !stateAbove.getValue(PoweredRailBlock.POWERED)
                    && !SableSubLevels.contains(level, pos)) {
                level.scheduleTick(pos, this, 1);
                NeighborUpdater updater = ((Level_neighborUpdaterAccess) level).getNeighborUpdater();
                if (updater instanceof CollectingNeighborUpdaterAccessor accessor) {
                    accessor.setCount(accessor.getMaxChainedNeighborUpdates() - suppression);
                }
            }
        }
        super.neighborChanged(state, level, pos, block, fromPos, notify);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos posAbove = pos.above();
        BlockState stateAbove = level.getBlockState(posAbove);
        if (stateAbove.is(Blocks.ACTIVATOR_RAIL) && !stateAbove.getValue(PoweredRailBlock.POWERED)
                && !SableSubLevels.contains(level, pos)) {
            this.carpet$shouldPower = true;
            try {
                level.setBlock(posAbove, stateAbove.setValue(PoweredRailBlock.POWERED, true),
                        Block.UPDATE_CLIENTS | Block.UPDATE_NONE);
            } finally {
                this.carpet$shouldPower = false;
            }
        }
    }
}
