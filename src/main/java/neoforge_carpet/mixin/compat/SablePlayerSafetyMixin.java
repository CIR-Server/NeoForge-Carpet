package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import neoforge_carpet.compat.PlotyardGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.Set;

@Mixin(ServerPlayer.class)
abstract class SablePlayerSafetyMixin {
    // Sable wraps these methods to project active ship coordinates first. Only the raw remainder is unsafe.
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$local(double x, double y, double z, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (PlotyardGuard.reject(player, player.serverLevel(), x, y, z)) ci.cancel();
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$teleport(ServerLevel level, double x, double y, double z,
                                         Set<RelativeMovement> relative, float yaw, float pitch,
                                         CallbackInfoReturnable<Boolean> cir) {
        if (PlotyardGuard.reject((ServerPlayer) (Object) this, level, x, y, z)) cir.setReturnValue(false);
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V",
            at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$world(ServerLevel level, double x, double y, double z,
                                      float yaw, float pitch, CallbackInfo ci) {
        if (PlotyardGuard.reject((ServerPlayer) (Object) this, level, x, y, z)) ci.cancel();
    }

    // Tracked ship beds use Sable's own redirect. Raw vanilla fallbacks must not load a plot as terrain.
    @Inject(method = "findRespawnAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private static void neoforgeCarpet$spawn(ServerLevel level, BlockPos pos, float angle, boolean forced,
                                             boolean alive, CallbackInfoReturnable<Optional<?>> cir) {
        if (pos != null && PlotyardGuard.unsafeSpawn(level, pos)) cir.setReturnValue(Optional.empty());
    }

    @ModifyReturnValue(method = "findRespawnPositionAndUseSpawnBlock", at = @At("RETURN"))
    private DimensionTransition neoforgeCarpet$checkTransition(DimensionTransition result) {
        if (result == null || !PlotyardGuard.unsafeSpawn(result.newLevel(), BlockPos.containing(result.pos()))) {
            return result;
        }
        ServerPlayer player = (ServerPlayer) (Object) this;
        return new DimensionTransition(player.server.overworld(), player, result.postDimensionTransition());
    }
}
