// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// This port keeps only the two easy rules of upstream's PrimedTntMixin (hardcodeTNTangle and
// tntPrimerMomentumRemoved); loggers and mergeTNT belong to other areas and are intentionally not
// duplicated here.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PrimedTnt.class)
abstract class PrimedTntMixin extends Entity {
    protected PrimedTntMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    // Both rules touch the primed velocity, so they are applied in one RETURN injection: the
    // hardcoded angle first, then the momentum removal (which wins when both rules are on,
    // matching upstream's application order).
    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("RETURN"))
    private void neoforgeCarpet$applyTntPrimeRules(Level level, double x, double y, double z,
                                                    LivingEntity primer, CallbackInfo ci) {
        double angle = CarpetSettings.hardcodeTNTangle.value();
        if (angle != -1.0D) {
            this.setDeltaMovement(-Math.sin(angle) * 0.02, 0.2, -Math.cos(angle) * 0.02);
        }
        if (CarpetSettings.tntPrimerMomentumRemoved.value()) {
            this.setDeltaMovement(new Vec3(0.0, 0.20000000298023224D, 0.0));
        }
    }
}
