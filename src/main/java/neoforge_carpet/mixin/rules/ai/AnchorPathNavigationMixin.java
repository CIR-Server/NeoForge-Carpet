package neoforge_carpet.mixin.rules.ai;

import java.util.Set;
import neoforge_carpet.rules.ai.AnchorChunk;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Run before alternative navigation implementations such as Sable.
@Mixin(value = PathNavigation.class, priority = 1100)
abstract class AnchorPathNavigationMixin implements AnchorChunk.Probe {
    @Unique private boolean carpet$checkingTongue;

    @Override public void carpet$tongueCheck(boolean active) {
        carpet$checkingTongue = active;
    }

    @Shadow @Final protected Mob mob;
    @Shadow protected Path path;
    @Shadow private BlockPos targetPos;
    @Shadow protected abstract boolean canUpdatePath();

    @Inject(method = "createPath(Ljava/util/Set;IZIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD"), cancellable = true)
    private void carpet$limitAnchorPaths(Set<BlockPos> targets, int range, boolean above, int reach, float distance,
                                        CallbackInfoReturnable<Path> result) {
        if (!CarpetSettings.ae2SpatialAnchorNoSpawning.value() || !(mob.level() instanceof ServerLevel level)
                || carpet$checkingTongue || targets.isEmpty() || mob.getY() < level.getMinBuildHeight()
                || !AnchorChunk.limited(mob, level) || !canUpdatePath()) return;
        // Vanilla returns an unfinished path to the same target without searching.
        if (path != null && !path.isDone() && targetPos != null && targets.contains(targetPos)) return;
        if (!AnchorChunk.allow(mob, level, true)) result.setReturnValue(null);
    }

    @Inject(method = "recomputePath", at = @At("HEAD"), cancellable = true)
    private void carpet$keepScheduledPath(CallbackInfo ci) {
        if (CarpetSettings.ae2SpatialAnchorNoSpawning.value()
                && ((MobActivity.Wakeable) mob).carpet$scheduledWalk()) ci.cancel();
    }
}
