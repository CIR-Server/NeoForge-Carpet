// Outcome timing follows Carpet: NeoForged 1.0.8's Explosion_scarpetEventMixin (MIT).
package neoforge_carpet.mixin.scarpet;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import neoforge_carpet.rules.scarpet.ScarpetRuleEvents;
import neoforge_carpet.script.CarpetEventServer.Event;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
abstract class ScarpetExplosionOutcomeMixin {
    @Shadow @Final
    private Level level;

    @Unique
    private List<Entity> carpet$affectedEntities;

    @Inject(method = "explode", at = @At("HEAD"))
    private void carpet$beginOutcome(CallbackInfo ci) {
        carpet$affectedEntities = level instanceof ServerLevel server && server.getServer().isSameThread()
                && Event.EXPLOSION_OUTCOME.isNeeded() ? new ArrayList<>() : null;
    }

    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void carpet$recordAffectedEntity(Entity entity, Vec3 velocity, Operation<Void> original) {
        original.call(entity, velocity);
        if (carpet$affectedEntities != null) {
            carpet$affectedEntities.add(entity);
        }
    }

    @Inject(method = "finalizeExplosion", at = @At("HEAD"))
    private void carpet$reportOutcome(boolean spawnParticles, CallbackInfo ci) {
        List<Entity> affectedEntities = carpet$affectedEntities;
        carpet$affectedEntities = null;
        if (affectedEntities != null && level instanceof ServerLevel server
                && Event.EXPLOSION_OUTCOME.isNeeded()) {
            // Detonate listeners have selected the list. The block states still exist at this point.
            ScarpetRuleEvents.reportExplosionOutcome(server, (Explosion) (Object) this, affectedEntities);
        }
    }
}
