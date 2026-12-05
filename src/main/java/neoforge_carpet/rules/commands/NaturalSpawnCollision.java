package neoforge_carpet.rules.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

public final class NaturalSpawnCollision {
    // Keep the bounds in step with BlockCollisions, including its one-block halo.
    private static final double EPSILON = 1.0E-7;

    private NaturalSpawnCollision() {
    }

    public static boolean canSkipBlockScan(ServerLevel level, AABB box) {
        int minX = Mth.floor(box.minX - EPSILON);
        int minY = Mth.floor(box.minY - EPSILON);
        int minZ = Mth.floor(box.minZ - EPSILON);
        int maxX = Mth.floor(box.maxX + EPSILON);
        int maxY = Mth.floor(box.maxY + EPSILON);
        int maxZ = Mth.floor(box.maxZ + EPSILON);
        int chunkX = (minX - 1) >> 4;
        int chunkZ = (minZ - 1) >> 4;
        if (chunkX != ((maxX + 1) >> 4) || chunkZ != ((maxZ + 1) >> 4)
                || ((minY - 1) >> 4) != ((maxY + 1) >> 4)
                || level.isOutsideBuildHeight(minY - 1) || level.isOutsideBuildHeight(maxY + 1)
                || (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1) > 32
                || !(level.getChunkForCollisions(chunkX, chunkZ) instanceof LevelChunk chunk)) {
            return false;
        }

        var section = chunk.getSection(chunk.getSectionIndex(minY));
        if (section.hasOnlyAir()) {
            return true;
        }
        // A shape in the halo may reach into the box. The native scan handles those cases.
        if (section.maybeHas(state -> state.hasLargeCollisionShape() || state.is(Blocks.MOVING_PISTON))) {
            return false;
        }
        var pos = new BlockPos.MutableBlockPos();
        var context = CollisionContext.empty();
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    pos.set(x, y, z);
                    var shape = chunk.getBlockState(pos).getCollisionShape(level, pos, context);
                    if (!shape.isEmpty() && (shape != Shapes.block()
                            || box.intersects(x, y, z, x + 1, y + 1, z + 1))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
