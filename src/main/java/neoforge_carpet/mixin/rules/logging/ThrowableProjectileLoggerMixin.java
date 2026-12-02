package neoforge_carpet.mixin.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.rules.logging.TrajectoryLogHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * projectiles logger for throwables, ported from Carpet: NeoForged 1.0.8's
 * {@code ThrowableProjectileMixin} (MIT). The trajectory is flushed when the projectile
 * is removed (hit, despawn or chunk unload).
 */
@Mixin(ThrowableProjectile.class)
public abstract class ThrowableProjectileLoggerMixin extends Entity {
    private TrajectoryLogHelper carpetThrowableLogger;

    public ThrowableProjectileLoggerMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
            at = @At("RETURN"))
    private void carpetThrowableLoggerInit(EntityType<?> entityType, Level level, CallbackInfo ci) {
        if (MetricsHud.isActive(Kind.PROJECTILES) && !level.isClientSide) {
            carpetThrowableLogger = new TrajectoryLogHelper(Kind.PROJECTILES);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void carpetThrowableLoggerTick(CallbackInfo ci) {
        if (carpetThrowableLogger != null && MetricsHud.isActive(Kind.PROJECTILES)) {
            carpetThrowableLogger.onTick(getX(), getY(), getZ(), getDeltaMovement());
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (carpetThrowableLogger != null && MetricsHud.isActive(Kind.PROJECTILES)) {
            carpetThrowableLogger.onFinish();
            carpetThrowableLogger = null;
        }
        super.remove(reason);
    }
}
