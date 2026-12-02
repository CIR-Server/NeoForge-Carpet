// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.helpers;

import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.SignalGetter;

/**
 * Quasi-connectivity helper shared by the piston and dispenser mixins.
 *
 * <p>{@code quasiConnectivity = 0} disables the rule entirely (the vanilla "block above" check
 * is replaced by {@code false}, so pistons/dispensers/droppers are not quasi-powered at all);
 * {@code 1} is vanilla behaviour; higher values extend the check upwards. The 1.21.1 equivalent
 * of upstream's {@code QuasiConnectivityValidator} lives here: iteration is clamped to the
 * world's build height so a large configured value can never walk past the top of the world (the
 * setting itself only bounds the value to 0..1024 because it cannot see a level).</p>
 */
public final class QuasiConnectivity {
    private QuasiConnectivity() {
    }

    /**
     * @return whether the block at {@code pos} is quasi-powered by any block up to
     *         {@code quasiConnectivity} blocks above it
     */
    public static boolean hasQuasiSignal(SignalGetter level, BlockPos pos) {
        int range = CarpetSettings.quasiConnectivity.value();
        if (range <= 0) {
            return false;
        }
        // LevelHeightAccessor is part of SignalGetter, so this works for every caller.
        range = Math.min(range, Math.max(1, level.getHeight()));
        for (int i = 1; i <= range; i++) {
            BlockPos above = pos.above(i);
            if (level.isOutsideBuildHeight(above)) {
                break;
            }
            if (level.hasNeighborSignal(above)) {
                return true;
            }
        }
        return false;
    }
}
