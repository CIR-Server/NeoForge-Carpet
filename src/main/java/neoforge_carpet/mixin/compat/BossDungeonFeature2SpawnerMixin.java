package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Same whole-dungeon suppression for the second Apotheosis boss dungeon variant.
 */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.gen.BossDungeonFeature2", remap = false)
abstract class BossDungeonFeature2SpawnerMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$disableDungeon(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> cir) {
        if (CarpetSettings.apotheosisBossDungeonDisabled.value()) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
