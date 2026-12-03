package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity", remap = false)
abstract class CreateCrusherLifetimeMixin {
    @Unique
    private LifetimeTracker.CrusherIntake neoforgeCarpet$intake;

    @WrapOperation(method = "intakeItem(Lnet/minecraft/world/entity/item/ItemEntity;)V", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private void neoforgeCarpet$recordIntake(ItemEntity item, Operation<Void> original) {
        neoforgeCarpet$intake = LifetimeTracker.markCrusherIntake(item);
        original.call(item);
    }

    @Inject(method = "applyRecipe()V", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/processing/recipe/ProcessingInventory;clear()V",
            ordinal = 1, shift = At.Shift.AFTER))
    private void neoforgeCarpet$recordMissingRecipe(CallbackInfo ci) {
        LifetimeTracker.markCrusherNoRecipe(neoforgeCarpet$intake);
    }

    @Inject(method = {"itemInserted(Lnet/minecraft/world/item/ItemStack;)V", "applyRecipe()V"},
            require = 0, at = @At("RETURN"))
    private void neoforgeCarpet$clearIntake(CallbackInfo ci) {
        neoforgeCarpet$intake = null;
    }
}
