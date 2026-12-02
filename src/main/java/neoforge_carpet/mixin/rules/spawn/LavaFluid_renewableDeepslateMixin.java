// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * renewableDeepslate (lava side): lava flowing onto water below y=0 in the overworld leaves
 * deepslate instead of stone.
 */
@Mixin(LavaFluid.class)
public abstract class LavaFluid_renewableDeepslateMixin {
    @Shadow
    protected abstract void fizz(LevelAccessor level, BlockPos pos);

    @Inject(method = "spreadTo",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/Block;defaultBlockState()Lnet/minecraft/world/level/block/state/BlockState;"),
            cancellable = true)
    private void carpet$generateDeepslate(LevelAccessor level, BlockPos pos, BlockState state, Direction direction,
                                          FluidState fluidState, CallbackInfo ci) {
        if (CarpetSettings.renewableDeepslate.value()
                && level instanceof Level realLevel
                && Level.OVERWORLD.equals(realLevel.dimension())
                && pos.getY() < 0) {
            level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), 3);
            this.fizz(level, pos);
            ci.cancel();
        }
    }
}
