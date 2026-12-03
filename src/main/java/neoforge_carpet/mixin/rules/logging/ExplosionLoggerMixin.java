package neoforge_carpet.mixin.rules.logging;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.rules.logging.ExplosionLogHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
abstract class ExplosionLoggerMixin implements ExplosionLogHelper.ExplosionAccess {
    @Shadow @Final private Level level;
    @Shadow @Final private boolean fire;

    @Unique
    private ExplosionLogHelper neoforgeCarpet$log;

    @Inject(method = "explode", at = @At("HEAD"))
    private void neoforgeCarpet$beginLog(CallbackInfo ci) {
        if (level instanceof ServerLevel serverLevel && serverLevel.getServer().isSameThread()
                && MetricsHud.isActive(Kind.EXPLOSIONS)) {
            neoforgeCarpet$log = new ExplosionLogHelper(MetricsHud.hasOption(Kind.EXPLOSIONS, "full"));
        }
    }

    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void neoforgeCarpet$recordImpulse(Entity entity, Vec3 velocity, Operation<Void> original) {
        var log = neoforgeCarpet$log;
        if (log == null || !log.recordsImpacts()) {
            original.call(entity, velocity);
            return;
        }
        Vec3 previous = entity.getDeltaMovement();
        original.call(entity, velocity);
        log.onEntityImpacted(entity, entity.getDeltaMovement().subtract(previous));
    }

    @Inject(method = "finalizeExplosion", at = @At("RETURN"))
    private void neoforgeCarpet$finishLog(boolean spawnParticles, CallbackInfo ci) {
        var log = neoforgeCarpet$log;
        neoforgeCarpet$log = null;
        if (log != null && level instanceof ServerLevel serverLevel) {
            log.onExplosionDone(serverLevel, (Explosion) (Object) this, fire);
        }
    }

    @Override
    public ExplosionLogHelper neoforgeCarpet$nativeLog() {
        return neoforgeCarpet$log;
    }

    @Override
    public boolean neoforgeCarpet$createsFire() {
        return fire;
    }
}
