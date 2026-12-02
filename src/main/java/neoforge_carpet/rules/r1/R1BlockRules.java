package neoforge_carpet.rules.r1;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;

/**
 * R1 block rules: structure block limit, cactus rotator, TNT merging, XP from explosions.
 *
 * <p>All four rules are stateless settings read at their call site, so this area has no mod-bus
 * listener, no startup override and no cached state to reset:</p>
 * <ul>
 *   <li>{@code structureBlockLimit} — {@code rules.world.StructureBlockEntity_limitsMixin} and
 *       {@code rules.r1.blockB.ServerboundSetStructureBlockPacket_limitsMixin};</li>
 *   <li>{@code rotatorBlock} — {@code rules.r1.blockB.DispenserBlock_rotatorBlockMixin} plus
 *       {@code helpers.BlockRotator#dispenserRotate};</li>
 *   <li>{@code mergeTNT} — {@code rules.r1.blockB.PrimedTntMergeMixin};</li>
 *   <li>{@code xpFromExplosions} — {@code rules.r1.blockB.BlockBehaviour_xpFromExplosionsMixin}.</li>
 * </ul>
 *
 * <p>Each mixin reads {@code CarpetSettings.<rule>.value()} per call, which is what makes a live
 * {@code /carpet} toggle take effect immediately; there is nothing that has to be registered or
 * re-applied when the server starts. The three lifecycle methods exist because {@code RuleHooks}
 * calls every area uniformly.</p>
 */
public final class R1BlockRules {
    private R1BlockRules() {
    }

    public static void register(IEventBus bus) {
        // No mod-bus listeners: every rule above is enforced inside a mixin/helper call site.
    }

    public static void applyStartup(MinecraftServer server) {
        // No startup override: no rule in this area caches a value or touches live server state.
    }

    public static void clear() {
        // No state to clear: the TNT merge counter lives on each PrimedTnt entity instance.
    }
}
