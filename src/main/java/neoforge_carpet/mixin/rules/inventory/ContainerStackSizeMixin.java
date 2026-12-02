package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.rules.inventory.ContainerStackLimits;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Container.class)
interface ContainerStackSizeMixin {
    @ModifyExpressionValue(method = "getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int neoforgeCarpet$containerLimit(int original, ItemStack stack) {
        return ContainerStackLimits.forContainer((Container) this, stack, original);
    }
}
