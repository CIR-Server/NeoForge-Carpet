package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity", remap = false)
abstract class CreateArmSearchMixin {
    // Keep Create's selection order, movement, redstone and actual extraction intact.
    // An empty simulated pickup cannot possibly be distributed to an output.
    @WrapOperation(method = "getDistributableAmount", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/mechanicalArm/ArmBlockEntity;simulateInsertion(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack carpet$skipEmptyOffer(ArmBlockEntity arm, ItemStack stack, Operation<ItemStack> original) {
        if (stack.isEmpty() && CarpetSettings.createBetterMechanicalArm.value()
                && arm.getLevel() instanceof ServerLevel && !arm.isVirtual()) return stack;
        return original.call(arm, stack);
    }
}
