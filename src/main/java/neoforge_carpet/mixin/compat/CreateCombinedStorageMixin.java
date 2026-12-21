package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateInputSlots;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.utility.SameSizeCombinedInvWrapper",
        "com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity$2"
}, remap = false)
abstract class CreateCombinedStorageMixin extends CombinedInvWrapper implements CreateInputSlots.Combined {
    @Override public IItemHandlerModifiable[] carpet$parts() { return itemHandler; }
}
