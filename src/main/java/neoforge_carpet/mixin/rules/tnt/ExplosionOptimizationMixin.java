package neoforge_carpet.mixin.rules.tnt;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import neoforge_carpet.rules.tnt.TntExplosionSources;
import neoforge_carpet.rules.tnt.TntRayCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
abstract class ExplosionOptimizationMixin {
    @Shadow @Final
    private Level level;

    @Inject(method = "explode", at = @At("HEAD"))
    private void neoforgeCarpet$beginRayTrace(CallbackInfo ci, @Share("tntRayTrace") LocalRef<TntRayCache> cache) {
        Explosion explosion = (Explosion) (Object) this;
        if (level instanceof ServerLevel && CarpetSettings.optimizedTNT.value()
                && TntExplosionSources.supportsRayRules(explosion.getDirectSourceEntity())) {
            cache.set(new TntRayCache(CarpetSettings.tntRandomRange.value(), explosion.radius()));
        }
    }

    @ModifyExpressionValue(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float neoforgeCarpet$sampleRayStrength(float vanilla,
                                                  @Share("tntRayTrace") LocalRef<TntRayCache> cache) {
        TntRayCache trace = cache.get();
        return trace == null ? vanilla : trace.randomSample(vanilla);
    }

    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState neoforgeCarpet$sampleBlock(Level level, BlockPos pos, Operation<BlockState> original,
                                                 @Share("tntRayTrace") LocalRef<TntRayCache> cache) {
        TntRayCache trace = cache.get();
        return trace == null ? original.call(level, pos) : trace.blockState(level, pos, original);
    }

    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState neoforgeCarpet$sampleFluid(Level level, BlockPos pos, Operation<FluidState> original,
                                                 @Share("tntRayTrace") LocalRef<TntRayCache> cache) {
        TntRayCache trace = cache.get();
        return trace == null ? original.call(level, pos) : trace.fluidState(level, pos, original);
    }
}
