package neoforge_carpet.compat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Only server-side, loaded links are eligible. Never load chunks to find either endpoint. */
public final class DisplayLinks {
    private static final Set<BlockEntity> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private DisplayLinks() {}

    public interface Link {
        BlockPos carpet$rawTarget();
        void carpet$setTarget(BlockPos target);
    }

    public record Move(BlockPos source, BlockPos target) {}

    public static synchronized void track(BlockEntity link) {
        if (link.getLevel() instanceof ServerLevel) ACTIVE.add(link);
    }

    public static synchronized void forget(BlockEntity link) {
        if (link.getLevel() instanceof ServerLevel) ACTIVE.remove(link);
    }

    public static synchronized List<Move> capture(ServerLevel level, Iterable<BlockPos> blocks, UnaryOperator<BlockPos> transform) {
        if (ACTIVE.isEmpty()) return List.of();
        Set<?> moving;
        if (blocks instanceof Set<?> set) {
            moving = set;
        } else {
            var positions = new HashSet<BlockPos>();
            for (var pos : blocks) positions.add(pos.immutable());
            moving = positions;
        }
        List<Move> moves = new ArrayList<>();
        for (var entity : ACTIVE) {
            if (entity.isRemoved() || entity.getLevel() != level || !(entity instanceof Link link)) continue;
            BlockPos source = entity.getBlockPos();
            BlockPos target = link.carpet$rawTarget();
            boolean moveSource = moving.contains(source);
            boolean moveTarget = moving.contains(target);
            if (moveSource || moveTarget) {
                moves.add(new Move(moveSource ? transform.apply(source) : source,
                        moveTarget ? transform.apply(target) : target));
            }
        }
        return moves;
    }

    public static void restore(ServerLevel level, List<Move> moves) {
        for (var move : moves) {
            if (level.hasChunkAt(move.source()) && level.getBlockEntity(move.source()) instanceof Link link) {
                link.carpet$setTarget(move.target());
            }
        }
    }
}
