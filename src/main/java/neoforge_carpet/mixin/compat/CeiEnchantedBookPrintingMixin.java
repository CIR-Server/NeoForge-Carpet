package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.serialization.DataResult;
import neoforge_carpet.compat.CeiEnchantedBook;
import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.OptionalInt;

@Pseudo
@Mixin(targets = "plus.dragons.createenchantmentindustry.common.fluids.printer.behaviour.EnchantedBookPrintingBehaviour", remap = false)
abstract class CeiEnchantedBookPrintingMixin implements CeiEnchantedBook {
    @Shadow @Final private Level level;
    @Unique private boolean neoforgeCarpet$restrictedTemplate;

    @Unique
    private static boolean neoforgeCarpet$freeCopies(Level level) {
        var rule = CarpetSettings.ceiPrinterNoExperienceCost;
        if (level != null && level.isClientSide) return ClientRuleCache.bool(rule.name, false);
        return rule.value();
    }

    // Keep CEI's item and nonempty-enchantment checks. Retain all stored enchantments on a free copy.
    @ModifyExpressionValue(method = "create", require = 0,
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;anyMatch(Ljava/util/function/Predicate;)Z"))
    private static boolean neoforgeCarpet$allowAllEnchantments(boolean denied, Level level,
            @Share("restricted") LocalBooleanRef restricted) {
        if (!denied || !neoforgeCarpet$freeCopies(level)) return denied;
        restricted.set(true);
        return false;
    }

    @ModifyReturnValue(method = "create", at = @At("RETURN"), require = 0)
    private static Optional<DataResult<?>> neoforgeCarpet$rememberException(Optional<DataResult<?>> result,
            @Share("restricted") LocalBooleanRef restricted) {
        if (restricted.get()) {
            result.ifPresent(data -> data.result().ifPresent(job ->
                    ((CeiEnchantedBook) job).neoforgeCarpet$markRestrictedTemplate()));
        }
        return result;
    }

    @Override
    public void neoforgeCarpet$markRestrictedTemplate() {
        neoforgeCarpet$restrictedTemplate = true;
    }

    @Inject(method = "isValid", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$checkCapacity(CallbackInfoReturnable<Boolean> cir) {
        if (neoforgeCarpet$freeCopies(level)) {
            cir.setReturnValue(true);
        } else if (neoforgeCarpet$restrictedTemplate) {
            // CEI caches the job. A template admitted only by this rule cannot outlive the override.
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getCost", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$freeBookCost(CallbackInfoReturnable<OptionalInt> cir) {
        if (neoforgeCarpet$freeCopies(level)) cir.setReturnValue(OptionalInt.of(0));
    }
}
