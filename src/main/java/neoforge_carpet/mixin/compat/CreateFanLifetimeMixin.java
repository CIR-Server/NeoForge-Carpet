package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.fan.processing.FanProcessing", remap = false)
abstract class CreateFanLifetimeMixin {
    @Unique
    private static final String PROCESS_ITEM =
            "applyProcessing(Lnet/minecraft/world/entity/item/ItemEntity;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z";

    @WrapOperation(method = PROCESS_ITEM, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private static void neoforgeCarpet$recordProcessedItem(ItemEntity entity, ItemStack result, Operation<Void> original) {
        original.call(entity, result);
        LifetimeTracker.itemProcessedByFan(entity);
    }

    @WrapOperation(method = PROCESS_ITEM, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private static void neoforgeCarpet$recordItemTransfer(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, LifetimeTracker.Removal.CREATE_FAN);
        original.call(entity);
    }
}
