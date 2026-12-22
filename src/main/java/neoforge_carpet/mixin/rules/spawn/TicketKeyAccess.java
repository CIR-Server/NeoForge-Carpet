package neoforge_carpet.mixin.rules.spawn;

import net.minecraft.server.level.Ticket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Ticket.class)
public interface TicketKeyAccess {
    @Accessor("key")
    Object carpet$ticketKey();
}
