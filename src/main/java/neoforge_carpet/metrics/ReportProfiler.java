package neoforge_carpet.metrics;

import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.ActiveProfiler;

/**
 * Record only the depth used by the requested report. In particular, /profile health
 * times the blockEntities phase once, without asking every ticker to build its name.
 * Nested push/pop calls still balance, including vanilla popPush and lazy labels.
 * This filter belongs to Carpet's sampler only. Other profilers in the tee see all calls.
 */
final class ReportProfiler extends ActiveProfiler {
    private final ServerProfiles.Mode mode;
    private int depth;
    private int scope;
    private int limit = Integer.MAX_VALUE;

    ReportProfiler(MinecraftServer server, ServerProfiles.Mode mode) {
        super(Util::getNanos, server::getTickCount, false);
        this.mode = mode;
    }

    @Override
    public void startTick() {
        depth = scope = 0;
        limit = Integer.MAX_VALUE;
        super.startTick();
    }

    @Override
    public void push(Supplier<String> name) {
        if (depth >= limit) depth++;
        else push(name.get());
    }

    @Override
    public void push(String name) {
        if (++depth > limit) return;
        super.push(name);
        if (scope != 0) return;
        // root / levels / world / tick / phase
        if (depth == 5 && "blockEntities".equals(name)) {
            scope = depth;
            limit = depth + (mode == ServerProfiles.Mode.HEALTH ? 0 : 1);
        } else if (depth == 5 && "entities".equals(name)) {
            scope = depth;
            // Entity type names sit under one additional "tick" section.
            limit = depth + (mode == ServerProfiles.Mode.ENTITIES ? 2 : 0);
        } else if (depth == 5 && "chunkSource".equals(name) && mode != ServerProfiles.Mode.HEALTH) {
            scope = limit = depth;
        } else if ("spawner".equals(name) || "tickBlocks".equals(name)) {
            scope = limit = depth;
        }
    }

    @Override
    public void pop() {
        if (depth <= limit) super.pop();
        if (depth == scope) {
            scope = 0;
            limit = Integer.MAX_VALUE;
        }
        if (depth > 0) depth--;
    }

    // No Carpet report consumes vanilla's debug counters.
    @Override public void incrementCounter(String name, int count) {}
    @Override public void incrementCounter(Supplier<String> name, int count) {}
}
