package neoforge_carpet.mixin.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.rules.logging.TrajectoryLogHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * fallingBlocks logger, ported from Carpet: NeoForged 1.0.8's
 * {@code FallingBlockEntityMixin} (MIT). The trajectory is flushed when the entity is
 * removed, matching upstream's {@code remove} override.
 */
@Mixin(FallingBlockEntity.class)
public abstract class FallingBlockEntityLoggerMixin extends Entity {
    private TrajectoryLogHelper carpetFallingBlockLogger;

    public FallingBlockEntityLoggerMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
            at = @At("RETURN"))
    private void carpetFallingBlockLoggerInit(EntityType<?> entityType, Level level, CallbackInfo ci) {
        if (MetricsHud.isActive(Kind.FALLING_BLOCKS) && !level.isClientSide) {
            carpetFallingBlockLogger = new TrajectoryLogHelper(Kind.FALLING_BLOCKS);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void carpetFallingBlockLoggerTick(CallbackInfo ci) {
        if (carpetFallingBlockLogger != null && MetricsHud.isActive(Kind.FALLING_BLOCKS)) {
            carpetFallingBlockLogger.onTick(getX(), getY(), getZ(), getDeltaMovement());
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (carpetFallingBlockLogger != null && MetricsHud.isActive(Kind.FALLING_BLOCKS)) {
            carpetFallingBlockLogger.onFinish();
            carpetFallingBlockLogger = null;
        }
        super.remove(reason);
    }
}
