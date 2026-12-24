package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import neoforge_carpet.compat.CeiEnchantedBook;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "plus.dragons.createenchantmentindustry.common.fluids.printer.PrinterBlockEntity", remap = false)
abstract class CeiPrinterNoExperienceMixin {
    // CEI treats zero as an invalid fluid. Compare 1 against 1 only inside the belt callbacks.
    // Never insert fluid or change the actual tank, template, book count or processing time.
    @WrapOperation(method = {"onItemEnters", "onItemHeld"}, require = 0,
            at = @At(value = "INVOKE", target = "Lplus/dragons/createenchantmentindustry/common/fluids/printer/behaviour/PrintingBehaviour;getRequiredFluidAmount(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/FluidStack;)I"))
    private int neoforgeCarpet$bookRequirement(@Coerce Object job, Level level, ItemStack item, FluidStack fluid,
            Operation<Integer> original, @Share("freeBook") LocalBooleanRef freeBook) {
        if (job instanceof CeiEnchantedBook && CarpetSettings.ceiPrinterNoExperienceCost.value()) {
            freeBook.set(true);
            return 1;
        }
        return original.call(job, level, item, fluid);
    }

    @ModifyExpressionValue(method = "onItemHeld", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/fluids/FluidStack;getAmount()I"))
    private int neoforgeCarpet$availableFluid(int amount, @Share("freeBook") LocalBooleanRef freeBook) {
        return freeBook.get() ? 1 : amount;
    }

    @WrapWithCondition(method = "onItemHeld", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/fluids/FluidStack;shrink(I)V"))
    private boolean neoforgeCarpet$chargeFluid(FluidStack stack, int amount,
            @Share("freeBook") LocalBooleanRef freeBook) {
        return !freeBook.get();
    }
}
