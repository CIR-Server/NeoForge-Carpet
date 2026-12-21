package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import neoforge_carpet.compat.CreateInputSlots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.depot.DepotItemHandler", remap = false)
abstract class CreateDepotHandlerMixin implements CreateInputSlots.Depot {
    @Shadow private DepotBehaviour behaviour;

    @Override public int carpet$activeSlots() {
        return ((CreateInputSlots.Depot) behaviour).carpet$activeSlots();
    }
}
