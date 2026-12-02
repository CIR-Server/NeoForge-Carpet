// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * renewableBlackstone: lava touching blue ice turns into blackstone instead of the vanilla stone
 * conversion, giving a renewable source of blackstone.
 */
@Mixin(LiquidBlock.class)
public abstract class LiquidBlock_renewableBlackstoneMixin {
    @Shadow
    @Final
    protected FlowingFluid fluid;

    @Shadow
    protected abstract void fizz(LevelAccessor level, BlockPos pos);

    @Inject(method = "shouldSpreadLiquid", at = @At("TAIL"), cancellable = true)
    private void carpet$receiveFluidToBlackstone(Level level, BlockPos pos, BlockState state,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (!CarpetSettings.renewableBlackstone.value() || !this.fluid.is(FluidTags.LAVA)) {
            return;
        }
        for (Direction direction : Direction.values()) {
            if (direction == Direction.DOWN) {
                continue;
            }
            if (level.getBlockState(pos.relative(direction)).is(Blocks.BLUE_ICE)) {
                level.setBlockAndUpdate(pos, Blocks.BLACKSTONE.defaultBlockState());
                this.fizz(level, pos);
                cir.setReturnValue(false);
            }
        }
    }
}
