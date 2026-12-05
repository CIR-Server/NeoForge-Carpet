package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.counter.CreateTransferCounters;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.chute.ChuteBlockEntity", remap = false)
abstract class CreateChuteTransferCounterMixin {
    @WrapOperation(method = {"handleDownwardOutput", "handleUpwardOutput"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/items/ItemHandlerHelper;insertItemStacked(Lnet/neoforged/neoforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack neoforgeCarpet$countInventoryOutput(IItemHandler inventory, ItemStack stack,
                                                         boolean simulate, Operation<ItemStack> original) {
        Item item = stack.getItem();
        int offered = stack.getCount();
        ItemStack remaining = original.call(inventory, stack, simulate);
        if (!simulate) {
            BlockEntity chute = (BlockEntity) (Object) this;
            CreateTransferCounters.record(chute.getLevel(), chute.getBlockPos(), item, offered - remaining.getCount());
        }
        return remaining;
    }

    @WrapOperation(method = {"handleDownwardOutput", "handleUpwardOutput"}, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/chute/ChuteBlockEntity;setItem(Lnet/minecraft/world/item/ItemStack;F)V"))
    private void neoforgeCarpet$countChuteOutput(@Coerce Object destination, ItemStack stack, float itemPosition,
                                                Operation<Void> original) {
        Item item = stack.getItem();
        int transferred = stack.getCount();
        original.call(destination, stack, itemPosition);
        if (destination != (Object) this) {
            BlockEntity chute = (BlockEntity) (Object) this;
            CreateTransferCounters.record(chute.getLevel(), chute.getBlockPos(), item, transferred);
        }
    }

    @WrapOperation(method = {"handleDownwardOutput", "handleUpwardOutput"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean neoforgeCarpet$countDroppedOutput(Level level, Entity entity, Operation<Boolean> original) {
        boolean spawned = original.call(level, entity);
        CreateTransferCounters.recordOutput(level, ((BlockEntity) (Object) this).getBlockPos(), entity, spawned);
        return spawned;
    }
}
