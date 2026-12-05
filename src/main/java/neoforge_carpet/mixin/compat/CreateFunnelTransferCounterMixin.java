package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.counter.CreateTransferCounters;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.funnel.FunnelBlockEntity", remap = false)
abstract class CreateFunnelTransferCounterMixin {
    @WrapOperation(method = "activateExtractor", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean neoforgeCarpet$countDroppedOutput(Level level, Entity entity, Operation<Boolean> original) {
        boolean spawned = original.call(level, entity);
        CreateTransferCounters.recordOutput(level, ((BlockEntity) (Object) this).getBlockPos(), entity, spawned);
        return spawned;
    }

    @WrapOperation(method = "activateExtractingBeltFunnel", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/belt/behaviour/DirectBeltInputBehaviour;handleInsertion(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack neoforgeCarpet$countBeltOutput(@Coerce Object behaviour, ItemStack stack, Direction side,
                                                    boolean simulate, Operation<ItemStack> original) {
        Item item = stack.getItem();
        int offered = stack.getCount();
        ItemStack remaining = original.call(behaviour, stack, side, simulate);
        if (!simulate) {
            BlockEntity funnel = (BlockEntity) (Object) this;
            CreateTransferCounters.record(funnel.getLevel(), funnel.getBlockPos(), item, offered - remaining.getCount());
        }
        return remaining;
    }

    @WrapOperation(method = "handleDirectBeltInput", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/InvManipulationBehaviour;insert(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack neoforgeCarpet$countBeltInput(@Coerce Object behaviour, ItemStack stack,
                                                   Operation<ItemStack> original, @Local(argsOnly = true) boolean simulate) {
        Item item = stack.getItem();
        int offered = stack.getCount();
        ItemStack remaining = original.call(behaviour, stack);
        if (!simulate) {
            BlockEntity funnel = (BlockEntity) (Object) this;
            CreateTransferCounters.record(funnel.getLevel(), funnel.getBlockPos(), item, offered - remaining.getCount());
        }
        return remaining;
    }
}
