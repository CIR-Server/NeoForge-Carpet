package neoforge_carpet.compat;

import net.minecraft.world.level.block.state.BlockState;

/** One per machine. Only consecutive misses in the same state can defer a scan. */
public final class CreateIdleRetry {
    private BlockState state;
    private long lastCheck;
    private long nextAttempt;
    private int misses;

    public boolean defer(long now, BlockState current) {
        if (state != current || now != lastCheck + 1) {
            state = current;
            misses = 0;
        }
        lastCheck = now;
        return misses >= 2 && now < nextAttempt;
    }

    public void record(boolean failed) {
        misses = failed ? Math.min(2, misses + 1) : 0;
        nextAttempt = lastCheck + 3;
    }
}
