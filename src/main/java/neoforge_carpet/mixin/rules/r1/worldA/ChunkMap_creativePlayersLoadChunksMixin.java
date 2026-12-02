// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** creativePlayersLoadChunks: creative players stop holding chunk tickets while the rule is off. */
@Mixin(ChunkMap.class)
public class ChunkMap_creativePlayersLoadChunksMixin {

    @Inject(method = "skipPlayer(Lnet/minecraft/server/level/ServerPlayer;)Z",
            at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$skipCreativePlayers(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (!CarpetSettings.creativePlayersLoadChunks.value() && player.isCreative()) {
            cir.setReturnValue(true);
        }
    }
}
