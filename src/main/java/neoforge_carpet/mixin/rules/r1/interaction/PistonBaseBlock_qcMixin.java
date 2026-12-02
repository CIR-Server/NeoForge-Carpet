// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.helpers.QuasiConnectivity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the quasi-connectivity section of {@code PistonBaseBlock.getNeighborSignal}.
 *
 * <p>1.21.1 keeps the vanilla "above" check in the same place as 1.0.8: after the direct
 * neighbour loop and the {@code hasSignal(pos, DOWN)} check, the method computes
 * {@code BlockPos.above()} and scans all directions except DOWN around it. Injecting at that
 * {@code BlockPos.above()} call (verified with javap on the 1.21.1 jar) cancels the whole tail and
 * returns the configured range instead.</p>
 */
@Mixin(PistonBaseBlock.class)
public class PistonBaseBlock_qcMixin {

    @Inject(
        method = "getNeighborSignal",
        cancellable = true,
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"
        )
    )
    private void carpet_checkQuasiSignal(SignalGetter level, BlockPos pos, Direction facing, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(QuasiConnectivity.hasQuasiSignal(level, pos));
    }
}
