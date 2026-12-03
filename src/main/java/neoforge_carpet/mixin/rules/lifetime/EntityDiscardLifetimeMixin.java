package neoforge_carpet.mixin.rules.lifetime;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityDiscardLifetimeMixin {
    @Inject(method = "onBelowWorld", at = @At("HEAD"))
    private void neoforgeCarpet$recordVoid(CallbackInfo ci) {
        if ((Object) this instanceof ItemEntity item) {
            LifetimeTracker.markRemoval(item, LifetimeTracker.Removal.VOID);
        }
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void neoforgeCarpet$classifyDiscard(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason == Entity.RemovalReason.DISCARDED) {
            LifetimeTracker.classifyDiscard((Entity) (Object) this);
        }
    }
}
