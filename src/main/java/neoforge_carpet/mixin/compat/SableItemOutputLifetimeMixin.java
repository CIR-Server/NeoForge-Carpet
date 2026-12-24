package neoforge_carpet.mixin.compat;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.entity.EntitySubLevelUtil", remap = false)
abstract class SableItemOutputLifetimeMixin {
    @Inject(method = "kickEntity(Ldev/ryanhcode/sable/sublevel/SubLevel;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), require = 0)
    private static void neoforgeCarpet$recordItemProjection(@Coerce Object subLevel, Entity entity, CallbackInfo ci) {
        neoforge_carpet.rules.ProjectileSources.projected(entity);
        LifetimeTracker.itemProjectedFromStructure(entity);
    }
}
