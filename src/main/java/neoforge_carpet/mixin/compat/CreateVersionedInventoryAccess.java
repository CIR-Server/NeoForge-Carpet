package neoforge_carpet.mixin.compat;

import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper", remap = false)
public interface CreateVersionedInventoryAccess {
    @Accessor("inventory")
    IItemHandlerModifiable neoforgeCarpet$wrappedInventory();
}
