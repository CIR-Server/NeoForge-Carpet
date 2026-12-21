package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.compat.CreateContraptionOverflow;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.funnel.FunnelMovementBehaviour", remap = false)
abstract class CreateContraptionFunnelLifetimeMixin {
    @WrapOperation(method = "succ", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/items/ItemHandlerHelper;insertItemStacked(Lnet/neoforged/neoforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack carpet$voidOverflow(IItemHandler storage, ItemStack stack, boolean simulate,
            Operation<ItemStack> original, @Local(argsOnly = true) MovementContext context) {
        return CreateContraptionOverflow.afterInsert(storage, original.call(storage, stack, simulate), simulate, context);
    }

    @WrapOperation(method = "succ", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;discard()V"))
    private void neoforgeCarpet$recordMountedFunnelCollection(Entity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, LifetimeTracker.Removal.CREATE_CONTRAPTION);
        original.call(entity);
    }
}
