package neoforge_carpet.mixin.rules.lifetime;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
abstract class CreeperLifetimeMixin {
    @Inject(method = "explodeCreeper", at = @At("HEAD"))
    private void neoforgeCarpet$recordExplosion(CallbackInfo ci) {
        LifetimeTracker.markRemovalIfAbsent((Entity) (Object) this,
                LifetimeTracker.Removal.CREEPER_EXPLOSION);
    }
}
