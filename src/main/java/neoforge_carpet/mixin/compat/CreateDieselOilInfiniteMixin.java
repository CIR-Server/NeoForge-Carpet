package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes every underground oil chunk report an effectively infinite reserve.
 * The pumpjack already treats Integer.MAX_VALUE as infinite and stops draining;
 * this getter also makes the oil scanner/goggles report the same state.
 */
@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.world.OilChunksSavedData", remap = false)
abstract class CreateDieselOilInfiniteMixin {
    @Inject(method = "getChunkOilAmount(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ChunkPos;)I",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$infiniteOil(ServerLevel level, ChunkPos pos,
                                                   CallbackInfoReturnable<Integer> cir) {
        if (CarpetSettings.createDieselUndergroundOilInfinite.value()) {
            cir.setReturnValue(Integer.MAX_VALUE);
        }
    }
}
