package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import neoforge_carpet.counter.CreateTransferCounters;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock", remap = false)
abstract class CreateFunnelInputCounterMixin {
    @WrapMethod(method = "tryInsert", require = 0)
    private static ItemStack neoforgeCarpet$countPickup(Level level, BlockPos pos, ItemStack stack,
                                                       boolean simulate, Operation<ItemStack> original) {
        Item item = stack.getItem();
        int offered = stack.getCount();
        ItemStack remaining = original.call(level, pos, stack, simulate);
        if (!simulate) {
            CreateTransferCounters.record(level, pos, item, offered - remaining.getCount());
        }
        return remaining;
    }
}
