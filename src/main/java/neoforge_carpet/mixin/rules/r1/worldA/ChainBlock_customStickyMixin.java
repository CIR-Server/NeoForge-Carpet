// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.api.BlockPistonBehaviourInterface;

import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/**
 * chainStone behaviour for vanilla chains.
 *
 * <p>{@code chainStone} is stored as a string ({@code FALSE}/{@code TRUE}/{@code STICK_TO_ALL}),
 * so the two conditions upstream reads from its enum become string comparisons here.</p>
 */
@Mixin(ChainBlock.class)
public class ChainBlock_customStickyMixin implements BlockPistonBehaviourInterface {

    @Override
    public boolean isSticky(BlockState state) {
        return !"FALSE".equals(CarpetSettings.chainStone.value());
    }

    @Override
    public boolean isStickyToNeighbor(Level level, BlockPos pos, BlockState state, BlockPos neighborPos,
                                      BlockState neighborState, Direction dir, Direction moveDir) {
        Axis axis = state.getValue(ChainBlock.AXIS);

        if (axis != dir.getAxis()) {
            return false;
        }

        if ("STICK_TO_ALL".equals(CarpetSettings.chainStone.value())) {
            return true;
        }
        // `this` is the chain block instance; the cast through Object is what upstream does to
        // compare against the block that owns this mixed-in method.
        if (neighborState.is((Block) (Object) this)) {
            return axis == neighborState.getValue(ChainBlock.AXIS);
        }
        if (neighborState.is(Blocks.END_ROD)) {
            return axis == neighborState.getValue(EndRodBlock.FACING).getAxis();
        }

        return Block.canSupportCenter(level, neighborPos, dir.getOpposite());
    }
}
