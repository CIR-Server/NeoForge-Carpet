package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.chute.ChuteBlockEntity", remap = false)
abstract class CreateChuteLifetimeMixin {
    @WrapOperation(method = "findEntities(F)V", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private void neoforgeCarpet$recordItemTransfer(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markCreateIntake(entity, ((BlockEntity) (Object) this).getBlockPos(),
                LifetimeTracker.Removal.CREATE_CHUTE);
        original.call(entity);
    }
}
