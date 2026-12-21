package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.foundation.collision.CollisionList;
import neoforge_carpet.compat.BearingOptimizer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider", remap = false)
abstract class CreateBearingCollisionMixin {
    @Inject(method = "collideEntities", at = @At("HEAD"), cancellable = true, require = 1)
    private static void carpet$checkBearing(@Coerce Entity entity, CallbackInfo ci,
            @Share("carpetActors") LocalRef<CollisionList> selected) {
        var actors = BearingOptimizer.select(entity);
        if (actors == null) return;
        if (actors.size == 0) ci.cancel();
        else selected.set(actors);
    }

    @ModifyExpressionValue(method = "collideEntities", require = 1, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/Contraption;getSimplifiedEntityColliders()Lcom/simibubi/create/foundation/collision/CollisionList;"))
    private static CollisionList carpet$useWorkingShapes(CollisionList all,
            @Share("carpetActors") LocalRef<CollisionList> selected) {
        return selected.get() == null ? all : selected.get();
    }
}
