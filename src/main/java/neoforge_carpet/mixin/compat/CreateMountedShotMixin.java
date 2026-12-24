package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.api.contraption.dispenser.MountedDispenseBehavior;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import neoforge_carpet.rules.ProjectileSources;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.behaviour.dispenser.DropperMovementBehaviour", remap = false)
abstract class CreateMountedShotMixin {
    // Mounted dispensers (including fire charges) can spawn projectiles with no owner.
    @WrapOperation(method = "visitNewPosition", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/api/contraption/dispenser/MountedDispenseBehavior;dispense(Lnet/minecraft/world/item/ItemStack;Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack carpet$mountedShot(MountedDispenseBehavior behavior, ItemStack stack,
                                         MovementContext context, BlockPos pos, Operation<ItemStack> original) {
        return ProjectileSources.mountedDispense(() -> original.call(behavior, stack, context, pos));
    }
}
