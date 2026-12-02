// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * renewableDeepslate (water side): a flowing (non-source) water block that gets converted by lava
 * below y=0 in the overworld becomes cobbled deepslate instead of cobblestone.
 */
@Mixin(LiquidBlock.class)
public abstract class LiquidBlock_renewableDeepslateMixin {
    @Shadow
    protected abstract void fizz(LevelAccessor level, BlockPos pos);

    @Inject(method = "shouldSpreadLiquid",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;isSource()Z"),
            cancellable = true)
    private void carpet$receiveFluidToDeepslate(Level level, BlockPos pos, BlockState state,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (CarpetSettings.renewableDeepslate.value()
                && !level.getFluidState(pos).isSource()
                && level.dimension() == Level.OVERWORLD
                && pos.getY() < 0) {
            level.setBlockAndUpdate(pos, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
            this.fizz(level, pos);
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
