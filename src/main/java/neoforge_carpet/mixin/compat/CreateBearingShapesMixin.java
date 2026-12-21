package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.foundation.collision.CollisionList;
import neoforge_carpet.compat.BearingOptimizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.Contraption", remap = false)
abstract class CreateBearingShapesMixin implements BearingOptimizer.Shapes {
    @Unique private CollisionList carpet$actorShapes;

    @Override
    public CollisionList carpet$workingShapes() {
        if (carpet$actorShapes == null) {
            carpet$actorShapes = BearingOptimizer.actorShapes((BearingContraption) (Object) this);
        }
        return carpet$actorShapes;
    }

    @Inject(method = "invalidateColliders", at = @At("HEAD"), require = 1)
    private void carpet$discardActorShapes(CallbackInfo ci) {
        carpet$actorShapes = null;
    }
}
