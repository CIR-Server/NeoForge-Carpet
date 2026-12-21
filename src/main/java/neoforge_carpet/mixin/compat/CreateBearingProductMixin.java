package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.compat.BearingOptimizer;
import neoforge_carpet.compat.CreateContraptionOverflow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.api.behaviour.movement.MovementBehaviour", remap = false)
interface CreateBearingProductMixin {
    @WrapOperation(method = "collectOrDropItem", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/items/ItemHandlerHelper;insertItem(Lnet/neoforged/neoforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack carpet$recordProduct(IItemHandler storage, ItemStack stack, boolean simulate,
                                            Operation<ItemStack> original, MovementContext context) {
        int count = stack.getCount();
        ItemStack remainder = original.call(storage, stack, simulate);
        if (!simulate && remainder.getCount() < count) BearingOptimizer.accepted(context, stack);
        return CreateContraptionOverflow.afterInsert(storage, remainder, simulate, context);
    }
}
