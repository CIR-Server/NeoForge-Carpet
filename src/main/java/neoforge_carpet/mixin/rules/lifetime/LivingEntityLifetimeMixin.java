package neoforge_carpet.mixin.rules.lifetime;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityLifetimeMixin {
    @Inject(method = "die", at = @At("HEAD"))
    private void neoforgeCarpet$recordDeathCause(DamageSource source, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (source.is(DamageTypes.GENERIC_KILL)) {
            LifetimeTracker.markRemovalIfAbsent(entity, LifetimeTracker.Removal.COMMAND_KILL);
        } else if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            LifetimeTracker.markRemovalIfAbsent(entity, LifetimeTracker.Removal.STRUCK_BY_LIGHTNING);
        } else if (source.getEntity() instanceof ServerPlayer) {
            LifetimeTracker.markRemovalIfAbsent(entity, LifetimeTracker.Removal.PLAYER_KILL);
        } else {
            LifetimeTracker.markRemovalIfAbsent(entity, LifetimeTracker.Removal.DEATH);
        }
    }
}
