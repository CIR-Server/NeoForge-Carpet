package neoforge_carpet.compat;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Call only with Sable installed. Use the level's own plot bounds, never hard-coded coordinates. */
public final class SableAccess {
    private SableAccess() {}

    public static boolean reserved(ServerLevel level, BlockPos target) {
        var container = SubLevelContainer.getContainer(level);
        return container != null && container.inBounds(target);
    }

    public static int loaded(ServerLevel level) {
        var container = SubLevelContainer.getContainer(level);
        return container == null ? 0 : container.getLoadedCount();
    }

    public static Vec3 project(Level level, Vec3 position) {
        return Sable.HELPER.projectOutOfSubLevel(level, position);
    }
}
