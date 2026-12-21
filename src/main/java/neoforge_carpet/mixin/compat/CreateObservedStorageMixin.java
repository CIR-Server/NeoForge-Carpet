package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateInputSlots;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The actual per-block stores, including writes through other capability wrappers. */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity$1",
        "com.simibubi.create.content.logistics.depot.DepotBehaviour$1",
        "com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterBlockEntity$1"
}, remap = false)
abstract class CreateObservedStorageMixin extends ItemStackHandler implements CreateInputSlots.Part {
    @Unique private CreateInputSlots carpet$slots;
    @Unique private int carpet$base;

    @Override public CreateInputSlots carpet$index() { return carpet$slots; }
    @Override public int carpet$offset() { return carpet$base; }

    @Override public void carpet$bind(CreateInputSlots index, int offset) {
        if (carpet$slots != null && carpet$slots != index) carpet$slots.retire();
        carpet$slots = index;
        carpet$base = offset;
    }

    // The write has already happened. Publish it before comparators/recipes can
    // re-enter the inventory from a different face.
    @Inject(method = "onContentsChanged", at = @At("HEAD"))
    private void carpet$slotChanged(int slot, CallbackInfo ci) {
        if (carpet$slots != null && carpet$slots.valid()) carpet$slots.changed(carpet$base + slot, getStackInSlot(slot));
    }

    @Override public void setSize(int size) {
        // ItemStackHandler.deserializeNBT replaces the entire list via setSize.
        carpet$bind(null, 0);
        super.setSize(size);
    }
}
