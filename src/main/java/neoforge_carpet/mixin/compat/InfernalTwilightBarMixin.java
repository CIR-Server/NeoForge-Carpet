package neoforge_carpet.mixin.compat;

import neoforge_carpet.api.InfernalBossLink;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Twilight Forest sends its own ADD payload and bypasses ServerBossEvent.addPlayer.
@Pseudo
@Mixin(targets = "twilightforest.entity.boss.bar.ServerTFBossBar", remap = false)
abstract class InfernalTwilightBarMixin {
    @Inject(method = "addPlayer", require = 0, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private void neoforgeCarpet$afterAdd(ServerPlayer player, CallbackInfo ci) {
        ((InfernalBossLink) this).neoforgeCarpet$sendInfernalBoss(player);
    }
}
