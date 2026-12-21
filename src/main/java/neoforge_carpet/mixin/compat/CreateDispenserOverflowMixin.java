package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.compat.CreateContraptionOverflow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.api.contraption.dispenser.MountedDispenseBehavior", remap = false)
interface CreateDispenserOverflowMixin {
    @WrapOperation(method = "placeItemInInventory", require = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/neoforged/neoforge/items/ItemHandlerHelper;insertItem(Lnet/neoforged/neoforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack carpet$voidOverflow(IItemHandler storage, ItemStack stack, boolean simulate,
            Operation<ItemStack> original, @Local(argsOnly = true) MovementContext context) {
        return CreateContraptionOverflow.afterInsert(storage, original.call(storage, stack, simulate), simulate, context);
    }
}
