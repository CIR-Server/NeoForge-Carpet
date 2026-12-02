// Compatibility for AE2 Lightning Tech's Overload TNT (ae2lt).
// LightningBlastTask destroys terrain through destroyBlockFast; cancelling it keeps the
// scheduled lightning strikes and entity damage while leaving every block intact.
package neoforge_carpet.mixin.compat;

import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.logic.world.LightningBlastTask", remap = false)
abstract class Ae2ltLightningBlastMixin {
    @Inject(method = "destroyBlockFast(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$skipTerrainDamage(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (NeoForgeCarpet.explosionNoBlockDamage()) {
            ci.cancel();
        }
    }
}
