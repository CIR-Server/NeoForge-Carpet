package neoforge_carpet.mixin.rules.tripwire;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TripWireHookBlock.class)
abstract class TripWireHookBlockMixin {
    // NeoForge's MC-129055 patch guards the write of the cached wire state. Relax it only for the
    // cut vanilla wire that caused this update, leaving the hook and neighboring wires to vanilla.
    @ModifyExpressionValue(method = "calculateState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isAir()Z"))
    private static boolean neoforgeCarpet$keepCutTripwire(boolean air, Level level, BlockPos hookPos,
            BlockState hook, boolean removing, boolean notifyNeighbors, int changedIndex, BlockState changedWire,
            @Local(ordinal = 1) BlockPos wirePos) {
        if (!air || level.isClientSide() || !CarpetSettings.tripwireDupeReintroduced.value()) {
            return air;
        }
        return !hook.is(Blocks.TRIPWIRE_HOOK) || changedIndex < 1 || changedWire == null
                || !changedWire.is(Blocks.TRIPWIRE) || !changedWire.getValue(TripWireBlock.DISARMED)
                || !wirePos.equals(hookPos.relative(hook.getValue(TripWireHookBlock.FACING), changedIndex));
    }
}
