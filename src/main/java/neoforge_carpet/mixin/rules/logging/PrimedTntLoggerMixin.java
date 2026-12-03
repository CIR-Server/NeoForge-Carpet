package neoforge_carpet.mixin.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.rules.logging.TNTLogHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TNT logger hooks, ported from Carpet: NeoForged 1.0.8's {@code PrimedTntMixin} (MIT).
 *
 * <p>Deliberately separate from the easy-area {@code rules.easy.PrimedTntMixin} that owns
 * the TNT rules (hardcodeTNTangle / tntPrimerMomentumRemoved / mergeTNT): both mixins can
 * target {@code PrimedTnt} as long as they use distinct fields and inject at distinct
 * points. This one only produces the {@code tnt} logger output.</p>
 *
 * <p>javap confirms the {@code (Level, double, double, double, LivingEntity)} constructor
 * chains into {@code (EntityType, Level)}, so the helper is created there: that also
 * covers TNT restored from disk or created by {@code /summon}.</p>
 */
@Mixin(PrimedTnt.class)
public abstract class PrimedTntLoggerMixin extends Entity implements TNTLogHelper.TrackedTnt {
    private TNTLogHelper carpetTntLogger;

    public PrimedTntLoggerMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V",
            at = @At("RETURN"))
    private void carpetTntLoggerInit(EntityType<?> entityType, Level level, CallbackInfo ci) {
        if (MetricsHud.isActive(Kind.TNT) && !level.isClientSide) {
            carpetTntLogger = new TNTLogHelper();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void carpetTntLoggerPrime(CallbackInfo ci) {
        neoforgeCarpet$capturePriming();
    }

    @Override
    public void neoforgeCarpet$capturePriming() {
        if (carpetTntLogger != null && !carpetTntLogger.initialized && MetricsHud.isActive(Kind.TNT)) {
            carpetTntLogger.onPrimed(getX(), getY(), getZ(), getDeltaMovement());
        }
    }

    @Override
    public void neoforgeCarpet$logDetonation() {
        if (carpetTntLogger != null && carpetTntLogger.initialized) {
            carpetTntLogger.onExploded(getX(), getY(), getZ(), this.level().getGameTime());
        }
    }
}
