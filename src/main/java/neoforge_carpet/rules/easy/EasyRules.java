// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.rules.easy;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;

/**
 * Easy rule behaviour: parrots, TNT priming, movable budding blocks, small vanilla tweaks and
 * the server-list ping rules.
 *
 * <p>Every rule in this area is enforced by a mixin ({@code mixin/rules/easy} and
 * {@code mixin/client/rules/easy}); the mixins read {@code CarpetSettings} directly, so a rule
 * change takes effect on the next vanilla code path without any extra state. The one piece of
 * bootstrapping that cannot live in a mixin is the budding-block registry scan used by
 * {@code movableAmethyst}: it is built once after the registries are frozen and cleared again
 * when the server stops, so mixins never walk the registry during piston movement.</p>
 *
 * <p>Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147, with
 * two documented corrections: the rule-off paths are vanilla-exact (upstream re-implementations
 * dropped the powder-snow parrot case and inverted {@code cleanLogs} - see the individual
 * mixins), and {@code pingPlayerListLimit} targets {@code buildPlayerStatus} because 1.21.1
 * moved the player-sample cap out of {@code tickServer} (upstream's {@code require = 0}
 * constant never matched there).</p>
 */
public final class EasyRules {
    private static boolean registered;

    private EasyRules() {
    }

    public static void register(IEventBus bus) {
        if (registered) {
            return;
        }
        registered = true;
        // All easy rules are mixin driven. Rule-change listeners are only needed for rules that
        // mutate live server state; none of the easy rules do, so there is nothing to subscribe
        // here. Kept as the documented wiring point because RuleHooks calls it once.
    }

    public static void applyStartup(MinecraftServer server) {
        // Registries are frozen by the time the server is constructed; snapshot the budding
        // blocks now so movableAmethyst only does a set lookup in the piston hot path.
        BuddingBlocks.refresh();
    }

    public static void clear() {
        BuddingBlocks.clear();
    }
}
