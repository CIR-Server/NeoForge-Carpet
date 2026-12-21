package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateInputSlots;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.item.ItemHelper", remap = false)
abstract class CreateSparseInputMixin {
    // Only advance Create's loop cursor, never substitute individual read or
    // extraction arguments. In particular, an exact pass must restart at zero.
    // Target the named loop variable so a changed loop can fall back to vanilla.
    @ModifyVariable(method = "extract(Lnet/neoforged/neoforge/items/IItemHandler;Ljava/util/function/Predicate;Lcom/simibubi/create/foundation/item/ItemHelper$ExtractionCountMode;IZ)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "LOAD", ordinal = 0), name = "slot", require = 0)
    private static int carpet$skipEmptyInputs(int slot, IItemHandler inventory) {
        return CreateInputSlots.nextSlot(inventory, slot);
    }
}
