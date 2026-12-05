package neoforge_carpet.mixin;

import java.util.Set;
import net.minecraft.server.network.ServerPlayerConnection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public interface TrackedEntityRecipientsAccess {
    @Accessor("seenBy")
    Set<ServerPlayerConnection> neoforgeCarpet$trackingConnections();
}
