package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "plus.dragons.createenchantmentindustry.integration.apotheosis.common.processing.socket.gem.gemCutter.GemCutting",
        remap = false)
abstract class CeiGemCuttingMixin {
    @Inject(method = "canCut(Ldev/shadowsoffire/apotheosis/socket/gem/Purity;)Z",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void neoforgeCarpet$limitCut(@Coerce Object purity, CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ()) {
            return;
        }
        String limit = CarpetSettings.ceiGemCutAllowance.value();
        if (limit.equals("perfect")) {
            return;
        }
        int inputRank = purity instanceof Enum<?> input ? neoforgeCarpet$inputRank(input.name()) : -1;
        int maximumRank = switch (limit) {
            case "chipped" -> 1;
            case "flawed" -> 2;
            case "normal" -> 3;
            case "flawless" -> 4;
            default -> 0;
        };
        // CEI upgrades one rank per cut.
        if (inputRank < 0 || inputRank >= maximumRank) {
            callback.setReturnValue(false);
        }
    }

    @Unique
    private static int neoforgeCarpet$inputRank(String purity) {
        return switch (purity) {
            case "CRACKED" -> 0;
            case "CHIPPED" -> 1;
            case "FLAWED" -> 2;
            case "NORMAL" -> 3;
            case "FLAWLESS" -> 4;
            case "PERFECT" -> 5;
            default -> -1;
        };
    }
}
