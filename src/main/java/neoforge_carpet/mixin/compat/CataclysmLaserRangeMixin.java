package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.LaserRange;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.entity.projectile.Laser_Beam_Entity", remap = false)
abstract class CataclysmLaserRangeMixin {
    @Unique private Vec3 neoforgeCarpet$laserStart;
    @Unique private boolean neoforgeCarpet$laserLastStep;

    // Cataclysm queries the whole motion vector BEFORE moving the beam.
    // Bound that query as well as the movement, retaining hits inside the final segment.
    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$boundLaser(CallbackInfo ci) {
        Entity beam = (Entity) (Object) this;
        neoforgeCarpet$laserStart = null;
        if (beam.level().isClientSide || !CarpetSettings.cataclysmLaserRangeLimit.value()) return;
        Vec3 velocity = beam.getDeltaMovement();
        double distance = beam.getPersistentData().getDouble(LaserRange.KEY);
        double scale = LaserRange.stepScale(distance, velocity.length());
        if (scale <= 0) {
            beam.discard();
            ci.cancel();
            return;
        }
        neoforgeCarpet$laserStart = beam.position();
        neoforgeCarpet$laserLastStep = scale < 1;
        if (neoforgeCarpet$laserLastStep) beam.setDeltaMovement(velocity.scale(scale));
    }

    @Inject(method = "tick()V", at = @At("RETURN"))
    private void neoforgeCarpet$measureLaser(CallbackInfo ci) {
        Vec3 start = neoforgeCarpet$laserStart;
        if (start == null) return;
        neoforgeCarpet$laserStart = null;
        Entity beam = (Entity) (Object) this;
        if (beam.isRemoved()) return;
        // Measure actual travel, including deflections. NeoForge saves this tag across unloads.
        var data = beam.getPersistentData();
        double total = data.getDouble(LaserRange.KEY) + start.distanceTo(beam.position());
        if (neoforgeCarpet$laserLastStep || !Double.isFinite(total) || total > LaserRange.LIMIT) {
            beam.discard();
        } else {
            data.putDouble(LaserRange.KEY, total);
        }
    }
}
