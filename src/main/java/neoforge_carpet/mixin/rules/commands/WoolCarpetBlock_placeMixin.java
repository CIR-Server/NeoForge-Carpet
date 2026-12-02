// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.commands;

import neoforge_carpet.counter.WoolTool;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Adds Carpet's carpet-placement hook to {@link WoolCarpetBlock}.
 *
 * <p>Vanilla has no placement event for the carpet color, so upstream Carpet merges a
 * {@code getStateForPlacement} override into {@code WoolCarpetBlock} (which does not
 * declare that method itself) and forwards the placement to {@link WoolTool}. The
 * client-side prediction call is filtered out by the {@code isClientSide} guard, and a
 * placement without a player (dispenser, structure block, commands) is ignored.</p>
 */
@Mixin(WoolCarpetBlock.class)
public abstract class WoolCarpetBlock_placeMixin extends Block {
    public WoolCarpetBlock_placeMixin(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (context.getPlayer() != null && !context.getLevel().isClientSide) {
            WoolTool.carpetPlacedAction(((WoolCarpetBlock) (Object) this).getColor(),
                    context.getPlayer(), context.getClickedPos(), (ServerLevel) context.getLevel());
        }
        return state;
    }
}
