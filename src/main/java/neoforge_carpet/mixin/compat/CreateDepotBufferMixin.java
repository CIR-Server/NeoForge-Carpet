package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateInputSlots;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.depot.DepotBehaviour", remap = false)
abstract class CreateDepotBufferMixin implements CreateInputSlots.Depot {
    @Shadow ItemStackHandler processingOutputBuffer;
    @Shadow public abstract ItemStack getHeldItemStack();

    @Override public int carpet$activeSlots() {
        // The main stack moves independently of the eight processing outputs.
        if (!(processingOutputBuffer instanceof CreateInputSlots.Part part)) return 9;
        int end = CreateInputSlots.buffer(part).end();
        return end == 0 && getHeldItemStack().isEmpty() ? 0 : end + 1;
    }

    @Inject(method = "clearContent", at = @At("HEAD"))
    private void carpet$clearBuffer(CallbackInfo ci) {
        if (processingOutputBuffer instanceof CreateInputSlots.Part part) part.carpet$bind(null, 0);
    }
}
