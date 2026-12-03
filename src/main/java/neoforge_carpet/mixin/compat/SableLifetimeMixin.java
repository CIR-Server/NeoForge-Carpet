package neoforge_carpet.mixin.compat;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.sublevel.SubLevelContainer", remap = false)
abstract class SableLifetimeMixin {
    @Shadow
    public abstract Level getLevel();

    @Inject(method = "allocateNewSubLevel", at = @At("RETURN"), require = 0)
    private void neoforgeCarpet$structureCreated(CallbackInfoReturnable<Object> cir) {
        LifetimeTracker.structureChanged(getLevel(), true);
    }

    @Inject(method = "removeSubLevel(IILdev/ryanhcode/sable/sublevel/storage/SubLevelRemovalReason;)V",
            at = @At("RETURN"), require = 0)
    private void neoforgeCarpet$structureRemoved(int x, int z, @Coerce Object reason, CallbackInfo ci) {
        if (reason instanceof Enum<?> removal && removal.name().equals("REMOVED")) {
            LifetimeTracker.structureChanged(getLevel(), false);
        }
    }
}
