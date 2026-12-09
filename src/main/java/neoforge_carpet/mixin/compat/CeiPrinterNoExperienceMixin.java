package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * CEI's printer normally shrinks its experience fluid when a print completes.
 * With the rule on, the tank is left unchanged; the print itself still runs.
 */
@Pseudo
@Mixin(targets = "plus.dragons.createenchantmentindustry.common.fluids.printer.PrinterBlockEntity", remap = false)
abstract class CeiPrinterNoExperienceMixin {
    @Redirect(method = "onItemHeld",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/fluids/FluidStack;shrink(I)V"),
            require = 0)
    private void neoforgeCarpet$keepExperience(FluidStack stack, int amount) {
        if (!CarpetSettings.ceiPrinterNoExperienceCost.value()) {
            stack.shrink(amount);
        }
    }
}
