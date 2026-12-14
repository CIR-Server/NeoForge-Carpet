package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.PlotyardGuard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class SableConnectionTeleportMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$preventPlotTeleport(double x, double y, double z, float yaw, float pitch,
                                                    Set<RelativeMovement> flags, CallbackInfo ci) {
        if (PlotyardGuard.reject(player, player.serverLevel(), x, y, z)) ci.cancel();
    }
}
