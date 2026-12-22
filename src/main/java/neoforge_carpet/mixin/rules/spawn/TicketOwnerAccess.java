package neoforge_carpet.mixin.rules.spawn;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.neoforged.neoforge.common.world.chunk.ForcedChunkManager$TicketOwner", remap = false)
public interface TicketOwnerAccess {
    @Accessor("id")
    ResourceLocation carpet$controllerId();

    @Accessor("owner")
    Comparable<?> carpet$owner();
}
