package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.NonNullList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Multiplies the amount consumed and produced per distillation batch while
 * keeping the recipe's processing time unchanged. A 2x rule therefore uses
 * 200 crude oil and produces twice the diesel/gasoline in the same 60 ticks.
 */
@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.content.distillation.DistillationTankBlockEntity", remap = false)
abstract class CreateDieselDistillationEfficiencyMixin {
    @Shadow
    int processingTime;

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/distillation/DistillationRecipe;getFluidIngredients()Lnet/minecraft/core/NonNullList;"),
            require = 0)
    private NonNullList<SizedFluidIngredient> neoforgeCarpet$scaleIngredients(@Coerce Object recipe) {
        Object value;
        try {
            value = recipe.getClass().getMethod("getFluidIngredients").invoke(recipe);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return NonNullList.create();
        }
        if (!(value instanceof NonNullList<?> raw)) {
            return NonNullList.create();
        }
        double multiplier = multiplier();
        if (multiplier == 1.0) {
            @SuppressWarnings("unchecked")
            NonNullList<SizedFluidIngredient> original = (NonNullList<SizedFluidIngredient>) raw;
            return original;
        }
        NonNullList<SizedFluidIngredient> scaled = NonNullList.create();
        for (Object element : raw) {
            if (element instanceof SizedFluidIngredient ingredient) {
                int amount = Math.max(1, (int) Math.round(ingredient.amount() * multiplier));
                scaled.add(new SizedFluidIngredient(ingredient.ingredient(), amount));
            }
        }
        return scaled;
    }

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lcom/jesz/createdieselgenerators/content/distillation/DistillationRecipe;getFluidResults()Lnet/minecraft/core/NonNullList;"),
            require = 0)
    private NonNullList<FluidStack> neoforgeCarpet$scaleResults(@Coerce Object recipe) {
        Object value;
        try {
            value = recipe.getClass().getMethod("getFluidResults").invoke(recipe);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return NonNullList.create();
        }
        if (!(value instanceof NonNullList<?> raw)) {
            return NonNullList.create();
        }
        double multiplier = multiplier();
        if (multiplier == 1.0) {
            @SuppressWarnings("unchecked")
            NonNullList<FluidStack> original = (NonNullList<FluidStack>) raw;
            return original;
        }
        NonNullList<FluidStack> scaled = NonNullList.create();
        for (Object element : raw) {
            if (element instanceof FluidStack stack) {
                int amount = Math.max(1, (int) Math.round(stack.getAmount() * multiplier));
                scaled.add(stack.copyWithAmount(amount));
            }
        }
        return scaled;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void neoforgeCarpet$restartStalledBatch(CallbackInfo ci) {
        if (neoforgeCarpet$isClient() || processingTime >= 0) {
            return;
        }
        try {
            var method = getClass().getDeclaredMethod("startProcessing");
            method.setAccessible(true);
            method.invoke(this);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private boolean neoforgeCarpet$isClient() {
        try {
            Object level = getClass().getMethod("getLevel").invoke(this);
            return level instanceof net.minecraft.world.level.Level value && value.isClientSide;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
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
