package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour", remap = false)
abstract class CreateContraptionDrillHardnessMixin {
    private static final long BEDROCK_COOLDOWN_MILLIS = 10_000L;
    private static volatile long neoforgeCarpet$stoneHardnessDisabledUntil;

    @WrapOperation(method = "tickBreaker", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getDestroySpeed(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float neoforgeCarpet$useStoneHardness(BlockState target, BlockGetter world, BlockPos position,
                                                 Operation<Float> original) {
        float hardness = original.call(target, world, position);
        long now = System.currentTimeMillis();
        if (target.is(Blocks.BEDROCK)) {
            if (now >= neoforgeCarpet$stoneHardnessDisabledUntil) {
                neoforgeCarpet$stoneHardnessDisabledUntil = now + BEDROCK_COOLDOWN_MILLIS;
            }
            return hardness;
        }
        if (now < neoforgeCarpet$stoneHardnessDisabledUntil) {
            return hardness;
        }
        if (!target.isAir() && hardness > 0 && target.getBlock().defaultDestroyTime() >= 0
                && CarpetSettings.createContraptionDrillStoneHardness.value()
                && getClass().getName().equals("com.simibubi.create.content.kinetics.drill.DrillMovementBehaviour")) {
            return Blocks.STONE.defaultBlockState().getDestroySpeed(world, position);
        }
        return hardness;
    }
}
