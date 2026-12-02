// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.rules.r1;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;

/**
 * R1 interaction rules: anti-cheat bypass, fill updates and quasi-connectivity.
 *
 * <p>All three rules are pure mixin behaviour and read their {@code CarpetSettings} value on
 * every call, so changing the rule takes effect immediately and there is no per-world state to
 * rebuild at startup. The only shared state is {@link #fillSkipUpdates()}: Carpet's
 * {@code impendingFillSkipUpdates} thread-local, which lets the structure-block path (and only
 * that path in this port - {@code /draw} and the custom-command path are Codex's work) suppress
 * neighbour/block updates while a structure is being placed.</p>
 *
 * <p>The flag is a {@link ThreadLocal} on purpose: structure placement runs on a server thread
 * while commands may already be running on it, and a plain {@code static boolean} would leak the
 * "skip updates" state into unrelated block changes.</p>
 */
public final class R1InteractionRules {
    private static final ThreadLocal<Boolean> SKIP_FILL_UPDATES = ThreadLocal.withInitial(() -> false);
    private static boolean registered;

    private R1InteractionRules() {
    }

    public static void register(IEventBus bus) {
        if (registered) {
            return;
        }
        registered = true;
        // No event listeners: antiCheatDisabled/fillUpdates/quasiConnectivity are read directly by
        // the mixins in neoforge_carpet.mixin.rules.r1.interaction, so there is nothing to wire.
        // Kept because RuleHooks calls this once per process.
    }

    public static void applyStartup(MinecraftServer server) {
        // Nothing cached. quasiConnectivity is clamped inside the helper against the level it is
        // queried on (the setting itself cannot be validated per-world without touching
        // CarpetSettings, which this area does not own).
    }

    public static void clear() {
        SKIP_FILL_UPDATES.remove();
    }

    /** @return true while block/neighbour updates must be suppressed for the current thread */
    public static boolean fillSkipUpdates() {
        return SKIP_FILL_UPDATES.get();
    }

    /**
     * Requests update suppression for the current thread.
     *
     * @param skip true to suppress updates
     * @return the previous flag value, to be handed back to {@link #endFillSkipUpdates(boolean)}
     */
    public static boolean beginFillSkipUpdates(boolean skip) {
        boolean previous = SKIP_FILL_UPDATES.get();
        if (skip) {
            SKIP_FILL_UPDATES.set(true);
        }
        return previous;
    }

    /** Restores the flag saved by {@link #beginFillSkipUpdates(boolean)} (including nesting). */
    public static void endFillSkipUpdates(boolean previous) {
        SKIP_FILL_UPDATES.set(previous);
    }
}
