package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import java.util.function.Predicate;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.rules.ai.MobOpportunities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.frog.Frog;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.soytutta.mynethersdelight.common.entity.ia.EatMagmaCakeGoal", remap = false)
abstract class MagmaCakeGoalMixin {
    @Shadow @Final private Frog frog;

    @WrapOperation(method = "findNearbyCake", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;findClosestMatch(Lnet/minecraft/core/BlockPos;IILjava/util/function/Predicate;)Ljava/util/Optional;"))
    private Optional<BlockPos> carpet$skipEmptyCakeSearch(BlockPos center, int radius, int height,
                                                          Predicate<BlockPos> test, Operation<Optional<BlockPos>> original) {
        if (frog.level() instanceof ServerLevel level && MobOpportunities.noMagmaCake(level, center, radius, height)) {
            return Optional.empty();
        }
        // Keep the mod's search order and tie breaking, including comparisons against held slices.
        return original.call(center, radius, height, test);
    }

    @ModifyReturnValue(method = "requestFeeding", at = @At("RETURN"), require = 0)
    private boolean carpet$wakeFedFrog(boolean accepted) {
        if (accepted && frog.level() instanceof ServerLevel) {
            ((MobActivity.Wakeable) frog).carpet$wake(false);
        }
        return accepted;
    }
}
