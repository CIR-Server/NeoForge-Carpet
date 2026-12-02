// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accessor for the chained-update counter used by {@code updateSuppressionBlock}. */
@Mixin(CollectingNeighborUpdater.class)
public interface CollectingNeighborUpdaterAccessor {

    @Accessor("count")
    void setCount(int count);

    @Accessor("maxChainedNeighborUpdates")
    int getMaxChainedNeighborUpdates();
}
