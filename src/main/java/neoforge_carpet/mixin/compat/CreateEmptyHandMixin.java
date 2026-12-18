package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import neoforge_carpet.compat.MovingDeployer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerHandler", remap = false)
abstract class CreateEmptyHandMixin {
    // Never cache a tool's attributes. Components and add-on bonuses can change between contacts.
    @WrapOperation(method = "activate", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getAttributeModifiers()Lnet/minecraft/world/item/component/ItemAttributeModifiers;"))
    private static ItemAttributeModifiers carpet$skipAirAttributes(ItemStack stack, Operation<ItemAttributeModifiers> original,
            @Local(argsOnly = true) DeployerFakePlayer player) {
        if (stack.isEmpty() && player instanceof MovingDeployer actor && actor.carpet$isMoving()
                && CarpetSettings.createBetterMovingDeployer.value()) return ItemAttributeModifiers.EMPTY;
        return original.call(stack);
    }
}
