package neoforge_carpet.mixin.rules;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import neoforge_carpet.mixin.rules.spawn.TicketKeyAccess;
import neoforge_carpet.mixin.rules.spawn.TicketOwnerAccess;
import neoforge_carpet.rules.ProjectileSources;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.UUID;

/** Per dimension. Count only the primary set, never its force-ticking mirror. */
@Mixin(DistanceManager.class)
abstract class ProjectileTicketMixin implements ProjectileSources.TicketOwners {
    @Unique
    private Object2IntOpenHashMap<UUID> carpet$entityTickets;

    @Override
    public boolean carpet$ownsTicket(UUID owner) {
        return carpet$entityTickets != null && carpet$entityTickets.containsKey(owner);
    }

    @Unique
    private void carpet$ticketDelta(Ticket<?> ticket, int delta) {
        Object key = ((TicketKeyAccess) (Object) ticket).carpet$ticketKey();
        if (key instanceof TicketOwnerAccess wrapped) key = wrapped.carpet$owner();
        if (key instanceof Entity entity) key = entity.getUUID();
        if (!(key instanceof UUID id)) return;
        if (delta > 0) {
            if (carpet$entityTickets == null) carpet$entityTickets = new Object2IntOpenHashMap<>();
            carpet$entityTickets.addTo(id, 1);
        } else if (carpet$entityTickets != null && carpet$entityTickets.addTo(id, -1) <= 1) {
            carpet$entityTickets.removeInt(id);
        }
    }

    @ModifyExpressionValue(method = "addTicket(JLnet/minecraft/server/level/Ticket;)V",
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lnet/minecraft/util/SortedArraySet;addOrGet(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object carpet$ticketAdded(Object actual, long chunk, Ticket<?> ticket) {
        // Refreshing an equivalent ticket returns the original entry.
        if (actual == ticket) carpet$ticketDelta(ticket, 1);
        return actual;
    }

    @ModifyExpressionValue(method = "removeTicket(JLnet/minecraft/server/level/Ticket;)V",
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lnet/minecraft/util/SortedArraySet;remove(Ljava/lang/Object;)Z"))
    private boolean carpet$ticketRemoved(boolean removed, long chunk, Ticket<?> ticket) {
        if (removed) carpet$ticketDelta(ticket, -1);
        return removed;
    }

    // These paths use Iterator.remove() instead of DistanceManager.removeTicket().
    @ModifyArg(method = {"purgeStaleTickets", "removeTicketsOnClosing"}, index = 1, require = 2,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/TickingTracker;removeTicket(JLnet/minecraft/server/level/Ticket;)V"))
    private Ticket<?> carpet$ticketPurged(Ticket<?> ticket) {
        carpet$ticketDelta(ticket, -1);
        return ticket;
    }
}
