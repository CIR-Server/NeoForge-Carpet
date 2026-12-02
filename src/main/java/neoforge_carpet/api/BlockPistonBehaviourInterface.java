// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.api;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Opt-in interface that gives a block control over how the piston
 * {@code PistonStructureResolver} treats it.
 *
 * <p>Upstream declares this in {@code carpet.fakes} and implements it on the chain block through
 * a mixin; the resolver mixin asks the interface before falling back to vanilla
 * {@code BlockState#canStickTo}. It lives in this area's mixin package because the port has no
 * {@code carpet.fakes} bridge for it.</p>
 */
public interface BlockPistonBehaviourInterface {

    /** @return whether this block is sticky in any way when moved by pistons */
    boolean isSticky(BlockState state);

    /**
     * @return whether the neighbouring block is pulled along when this block is moved by pistons
     */
    boolean isStickyToNeighbor(Level level, BlockPos pos, BlockState state, BlockPos neighborPos,
                               BlockState neighborState, Direction dir, Direction moveDir);
}
