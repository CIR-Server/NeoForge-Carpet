// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.helpers.QuasiConnectivity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Replaces the vanilla "is the block above powered" half of {@code DispenserBlock.neighborChanged}
 * with the configurable {@link QuasiConnectivity} range. The neighbour block positions are read
 * from the Level directly, which is why this is a redirect of the second {@code hasNeighborSignal}
 * call (ordinal 1) rather than an inject.
 */
@Mixin(DispenserBlock.class)
public class DispenserBlock_qcMixin {

    @Redirect(
        method = "neighborChanged",
        at = @At(
            value = "INVOKE",
            ordinal = 1,
            target = "Lnet/minecraft/world/level/Level;hasNeighborSignal(Lnet/minecraft/core/BlockPos;)Z"
        )
    )
    private boolean carpet_hasQuasiSignal(Level _level, BlockPos above, BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        return QuasiConnectivity.hasQuasiSignal(level, pos);
    }
}
