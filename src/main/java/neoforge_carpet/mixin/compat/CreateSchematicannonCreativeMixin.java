package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Treats attached inventories as a creative crate while printing a schematic. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity", remap = false)
abstract class CreateSchematicannonCreativeMixin {
    @Shadow
    public boolean hasCreativeCrate;

    @Inject(method = "tick", at = @At("HEAD"))
    private void neoforgeCarpet$beforeTick(CallbackInfo ci) {
        if (CarpetSettings.createCannonNoConsume.value()) {
            hasCreativeCrate = true;
        }
    }

    @Inject(method = "tickPrinter", at = @At("HEAD"))
    private void neoforgeCarpet$beforePrint(CallbackInfo ci) {
        if (CarpetSettings.createCannonNoConsume.value()) {
            hasCreativeCrate = true;
        }
    }

    @Inject(method = "findInventories", at = @At("RETURN"))
    private void neoforgeCarpet$afterInventoryScan(CallbackInfo ci) {
        if (CarpetSettings.createCannonNoConsume.value()) {
            hasCreativeCrate = true;
        }
    }
}
