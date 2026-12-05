package neoforge_carpet.compat;

import java.util.function.IntSupplier;
import neoforge_carpet.metrics.lifetime.LifetimeTracker.Removal;

public final class CirCleanupTracking {
    private static final ThreadLocal<Boolean> AUTOMATIC = new ThreadLocal<>();

    private CirCleanupTracking() {
    }

    public static int automatic(IntSupplier cleanup) {
        Boolean previous = AUTOMATIC.get();
        AUTOMATIC.set(true);
        try {
            return cleanup.getAsInt();
        } finally {
            if (previous == null) {
                AUTOMATIC.remove();
            } else {
                AUTOMATIC.set(previous);
            }
        }
    }

    public static Removal recoveryReason() {
        return Boolean.TRUE.equals(AUTOMATIC.get()) ? Removal.CIR_AUTO_CLEANUP : Removal.CIR_MANUAL_CLEANUP;
    }
}
