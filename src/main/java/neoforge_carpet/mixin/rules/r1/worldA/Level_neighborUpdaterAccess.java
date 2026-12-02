// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.redstone.NeighborUpdater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes {@code Level#neighborUpdater} so the barrier update-suppression mixin can shorten the
 * remaining chained-update budget, which is what upstream's {@code LevelInterface#getNeighborUpdater}
 * does (this port has no broad {@code LevelInterface}).
 */
@Mixin(Level.class)
public interface Level_neighborUpdaterAccess {

    @Accessor("neighborUpdater")
    NeighborUpdater getNeighborUpdater();
}
