package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateInputSlots;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterInventoryWrapper", remap = false)
abstract class CreateFermenterSourceMixin implements CreateInputSlots.Source {
    @Shadow private IItemHandlerModifiable itemHandler;

    @Override public CreateInputSlots carpet$inputs() {
        return itemHandler instanceof CreateInputSlots.Source source ? source.carpet$inputs() : null;
    }
}
