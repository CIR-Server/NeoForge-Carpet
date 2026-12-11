package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.settings.CarpetSettings;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scale recipe views in the tank only. Never mutate the shared recipe or restart an idle tank. */
@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.content.distillation.DistillationTankBlockEntity", remap = false)
abstract class CreateDieselDistillationEfficiencyMixin {
    // Match the exact predicate in the compiler-generated recipe filter, independent of lambda numbering.
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/crafting/SizedFluidIngredient;test(Lnet/neoforged/neoforge/fluids/FluidStack;)Z"))
    private boolean carpet$canStart(SizedFluidIngredient ingredient, FluidStack available, Operation<Boolean> original) {
        return original.call(ingredient, available)
                && available.getAmount() >= (long) ingredient.amount() * carpet$multiplier();
    }

    // The running check, final check and drain must agree. Never multiply the actual tank contents.
    @ModifyExpressionValue(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/crafting/SizedFluidIngredient;amount()I"))
    private int carpet$inputAmount(int amount) {
        return Math.clamp((long) amount * carpet$multiplier(), 0, Integer.MAX_VALUE);
    }

    // Compare capacity in recipe units. This avoids copying result lists on every processing tick.
    @ModifyExpressionValue(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;getSpace()I"))
    private int carpet$outputCapacity(int space) {
        return space / carpet$multiplier();
    }

    @ModifyArg(method = "tick", index = 0, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private FluidStack carpet$output(FluidStack result) {
        int scale = carpet$multiplier();
        return scale == 1 ? result : result.copyWithAmount(Math.clamp((long) result.getAmount() * scale, 0, Integer.MAX_VALUE));
    }

    @Unique
    private static int carpet$multiplier() {
        return switch (CarpetSettings.createDieselDistillationEfficiency.value()) {
            case "2x" -> 2;
            case "4x" -> 4;
            case "8x" -> 8;
            default -> 1;
        };
    }
}
