package neoforge_carpet.mixin.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.rules.logging.TrajectoryLogHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * projectiles logger for arrows, ported from Carpet: NeoForged 1.0.8's
 * {@code AbstractArrowMixin} (MIT).
 *
 * <p>Upstream creates the helper in the coordinate constructor. javap shows that in 1.21.1
 * both other {@code AbstractArrow} constructors chain into
 * {@code (EntityType, Level)} (the original builds on it, and the living-entity one calls
 * the coordinate one), so hooking the root constructor covers player-shot, mob-shot and
 * {@code /summon} arrows in one place.</p>
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowLoggerMixin extends Entity {
    private TrajectoryLogHelper carpetArrowLogger;

    public AbstractArrowLoggerMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
            at = @At("RETURN"))
    private void carpetArrowLoggerInit(EntityType<?> entityType, Level level, CallbackInfo ci) {
        if (MetricsHud.isActive(Kind.PROJECTILES) && !level.isClientSide) {
            carpetArrowLogger = new TrajectoryLogHelper(Kind.PROJECTILES);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void carpetArrowLoggerTick(CallbackInfo ci) {
        if (carpetArrowLogger != null && MetricsHud.isActive(Kind.PROJECTILES)) {
            carpetArrowLogger.onTick(getX(), getY(), getZ(), getDeltaMovement());
        }
    }

    @Inject(method = "onHitEntity", at = @At("RETURN"))
    private void carpetArrowLoggerHitEntity(EntityHitResult hitResult, CallbackInfo ci) {
        finishLogger();
    }

    @Inject(method = "onHitBlock", at = @At("RETURN"))
    private void carpetArrowLoggerHitBlock(BlockHitResult hitResult, CallbackInfo ci) {
        finishLogger();
    }

    private void finishLogger() {
        if (carpetArrowLogger != null && MetricsHud.isActive(Kind.PROJECTILES)) {
            carpetArrowLogger.onFinish();
            carpetArrowLogger = null;
        }
    }
}
