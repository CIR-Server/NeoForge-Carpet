package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.funnel.FunnelBlock", remap = false)
abstract class CreateFunnelLifetimeMixin {
    @WrapOperation(method = "entityInside", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;discard()V"))
    private void neoforgeCarpet$recordItemTransfer(Entity entity, Operation<Void> original,
                                                   @Local(argsOnly = true) BlockPos pos) {
        LifetimeTracker.markCreateIntake(entity, pos, LifetimeTracker.Removal.CREATE_FUNNEL);
        original.call(entity);
    }
}
