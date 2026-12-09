package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Scales the distillation processing duration. A 2x rule makes the tower finish
 * in half the time; crude oil input and diesel/gasoline output stay unchanged.
 * The same redirected duration feeds both startProcessing and the progress bar.
 */
@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.content.distillation.DistillationTankBlockEntity", remap = false)
abstract class CreateDieselDistillationEfficiencyMixin {
    @Redirect(method = {"tick", "startProcessing"},
            at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/distillation/DistillationRecipe;getProcessingDuration()I"),
            require = 0)
    private int neoforgeCarpet$scaleDuration(@Coerce Object recipe) {
        try {
            int duration = (int) recipe.getClass().getMethod("getProcessingDuration").invoke(recipe);
            double multiplier = multiplier();
            if (multiplier == 1.0) {
                return duration;
            }
            return Math.max(1, (int) Math.round(duration / multiplier));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 1;
        }
    }

    private static double multiplier() {
        return switch (CarpetSettings.createDieselDistillationEfficiency.value()) {
            case "0.5x" -> 0.5;
            case "2x" -> 2.0;
            case "4x" -> 4.0;
            case "8x" -> 8.0;
            default -> 1.0;
        };
    }
}
