package neoforge_carpet.mixin.rules.spawn;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.SortedArraySet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DistanceManager.class)
public interface ForcedTicketsAccess {
    @Accessor("forcedTickets")
    Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> carpet$forcedTickets();
}
