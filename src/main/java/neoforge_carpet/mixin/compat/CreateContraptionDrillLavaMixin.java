package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes source lava at Y >= -59 before a contraption drill processes the target block. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour", remap = false)
abstract class CreateContraptionDrillLavaMixin {
    @Inject(method = "visitNewPosition", at = @At("HEAD"), require = 0)
    private void neoforgeCarpet$removeLava(MovementContext context, BlockPos position, CallbackInfo ci) {
        if (!CarpetSettings.createContraptionDrillRemovesLava.value()
                || !getClass().getName().equals("com.simibubi.create.content.kinetics.drill.DrillMovementBehaviour")
                || context.world.isClientSide
                || position.getY() < -59) {
            return;
        }
        BlockState state = context.world.getBlockState(position);
        if (state.is(Blocks.LAVA) && state.getFluidState().isSource()) {
            context.world.setBlock(position, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
