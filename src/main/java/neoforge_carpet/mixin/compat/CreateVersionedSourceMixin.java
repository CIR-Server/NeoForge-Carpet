package neoforge_carpet.mixin.compat;

import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper;
import neoforge_carpet.compat.CreateInputSlots;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper", remap = false)
abstract class CreateVersionedSourceMixin implements CreateInputSlots.Source {
    @Shadow private IItemHandlerModifiable inventory;
    @Unique private CreateInputSlots carpet$slots;

    @Override public CreateInputSlots carpet$inputs() {
        if (((Object) this).getClass() != VersionedInventoryWrapper.class
                || !(inventory instanceof CreateInputSlots.Combined combined)) return null;
        if (carpet$slots == null || !carpet$slots.valid())
            carpet$slots = CreateInputSlots.connect(combined, inventory.getSlots());
        return carpet$slots;
    }
}
