package neoforge_carpet.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Set;

// Timing thresholds and particle colors follow Carpet's PathfindingVisualizer (see NOTICE.md).
public final class PathfindingLog {
    private static final double VIEW_DISTANCE_SQUARED = 1000.0;
    private static final DustParticleOptions YELLOW = dust(1.0F);
    private static final DustParticleOptions ORANGE = dust(0.5F);
    private static final DustParticleOptions RED = dust(0.0F);

    private PathfindingLog() {
    }

    public static void report(ServerLevel level, Mob mob, Set<BlockPos> targets, Path path, double milliseconds) {
        Vec3 start = mob.position();
        Vec3 end = path == null ? closestTarget(start, targets) : Vec3.atBottomCenterOf(path.getTarget());
        if (end == null) {
            return;
        }
        ParticleOptions accent = path != null && path.canReach() ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.ANGRY_VILLAGER;
        for (ServerPlayer player : level.players()) {
            String option = MetricsHud.subscriptionOption(player, MetricsHud.Kind.PATHFINDING);
            if (option == null || (player.distanceToSqr(start) > VIEW_DISTANCE_SQUARED
                    && player.distanceToSqr(end) > VIEW_DISTANCE_SQUARED)) {
                continue;
            }
            int threshold;
            try {
                threshold = Integer.parseInt(option);
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (milliseconds < threshold) {
                continue;
            }
            double ratio = milliseconds / Math.max(1, threshold);
            DustParticleOptions color = ratio < 2.0 ? YELLOW : ratio < 4.0 ? ORANGE : RED;
            draw(level, player, start, end, color, accent);
        }
    }

    private static Vec3 closestTarget(Vec3 start, Set<BlockPos> targets) {
        Vec3 closest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (BlockPos target : targets) {
            Vec3 at = Vec3.atBottomCenterOf(target);
            double squared = start.distanceToSqr(at);
            if (squared < distance) {
                closest = at;
                distance = squared;
            }
        }
        return closest;
    }

    private static void draw(ServerLevel level, ServerPlayer viewer, Vec3 start, Vec3 end,
                             DustParticleOptions color, ParticleOptions accent) {
        int steps = Math.max(1, (int) Math.min(32, Math.ceil(start.distanceTo(end) * 2.0)));
        for (int step = 0; step < steps; step++) {
            Vec3 at = start.lerp(end, (double) step / steps);
            level.sendParticles(viewer, color, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(viewer, accent, true, end.x, end.y + 0.25, end.z, 1, 0, 0, 0, 0);
    }

    private static DustParticleOptions dust(float green) {
        return new DustParticleOptions(new Vector3f(1.0F, green, 0.0F), 1.0F);
    }
}
