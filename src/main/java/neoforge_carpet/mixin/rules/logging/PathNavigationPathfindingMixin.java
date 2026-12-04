package neoforge_carpet.mixin.rules.logging;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.rules.logging.PathfindingLog;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(PathNavigation.class)
abstract class PathNavigationPathfindingMixin {
    @WrapOperation(method = "createPath(Ljava/util/Set;IZIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/pathfinder/PathFinder;findPath(Lnet/minecraft/world/level/PathNavigationRegion;Lnet/minecraft/world/entity/Mob;Ljava/util/Set;FIF)Lnet/minecraft/world/level/pathfinder/Path;"))
    private Path neoforgeCarpet$logPathfinding(PathFinder finder, PathNavigationRegion region, Mob mob,
                                              Set<BlockPos> targets, float range, int distance, float multiplier,
                                              Operation<Path> original) {
        if (!(mob.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !MetricsHud.isActive(MetricsHud.Kind.PATHFINDING)) {
            return original.call(finder, region, mob, targets, range, distance, multiplier);
        }
        long start = System.nanoTime();
        Path path = original.call(finder, region, mob, targets, range, distance, multiplier);
        PathfindingLog.report(level, mob, targets, path, (System.nanoTime() - start) / 1_000_000.0);
        return path;
    }
}
