package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import neoforge_carpet.compat.CreateInputSlots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity", remap = false)
abstract class CreateVaultClearMixin {
    @Inject(method = "clearContent", at = @At("HEAD"))
    private void carpet$clearRawSlots(CallbackInfo ci) {
        var storage = ((ItemVaultBlockEntity) (Object) this).getInventoryOfBlock();
        if (storage instanceof CreateInputSlots.Part part) part.carpet$bind(null, 0);
    }
}
