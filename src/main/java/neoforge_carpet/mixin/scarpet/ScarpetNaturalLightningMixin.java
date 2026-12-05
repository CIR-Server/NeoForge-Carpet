// Adapted from Carpet: NeoForged 1.0.8's ServerLevel_scarpetMixin (MIT).
package neoforge_carpet.mixin.scarpet;

import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.script.CarpetEventServer.Event;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ScarpetNaturalLightningMixin {
    @Inject(method = "tickChunk", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private void carpet$reportNaturalLightning(LevelChunk chunk, int randomTickSpeed, CallbackInfo ci,
                                                 @Local BlockPos strike, @Local(ordinal = 1) boolean skeletonTrap) {
        if (Event.LIGHTNING.isNeeded()) {
            Event.LIGHTNING.onWorldEventFlag((ServerLevel) (Object) this, strike, skeletonTrap ? 1 : 0);
        }
    }
}
