// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TntBlock.class)
abstract class TntBlock_noUpdateMixin {
    // tntDoNotUpdate: TNT placed next to a power source waits for an update instead of priming
    // immediately on placement.
    @Redirect(method = "onPlace", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;hasNeighborSignal(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean neoforgeCarpet$skipPlacementPrime(Level level, BlockPos pos) {
        return !CarpetSettings.tntDoNotUpdate.value() && level.hasNeighborSignal(pos);
    }
}
