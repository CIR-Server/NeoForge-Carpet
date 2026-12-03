package neoforge_carpet.mixin.rules.lifetime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HopperBlockEntity.class)
abstract class HopperLifetimeMixin {
    @WrapOperation(method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private static void neoforgeCarpet$recordCollection(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, LifetimeTracker.Removal.HOPPER);
        original.call(entity);
    }
}
