package neoforge_carpet.mixin.rules.ai;

import neoforge_carpet.rules.ai.AnchorChunk;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MoveToTargetSink.class)
abstract class AnchorWalkTargetMixin {
    // A failed search normally triggers a random fallback search. Avoid both while cooling down.
    @Inject(method = "tryComputePath", at = @At("HEAD"), cancellable = true)
    private void carpet$skipFallback(Mob mob, WalkTarget target, long now, CallbackInfoReturnable<Boolean> result) {
        if (CarpetSettings.ae2SpatialAnchorNoSpawning.value() && mob.level() instanceof ServerLevel level
                && mob.getNavigation().isDone() && AnchorChunk.limited(mob, level)
                && !AnchorChunk.allow(mob, level, false)) result.setReturnValue(false);
    }
}
