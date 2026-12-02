package neoforge_carpet.mixin;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.counter.WoolTool;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Adapted from Carpet: NeoForged's HopperBlockEntity_counterMixin (see NOTICE.md).
@Mixin(HopperBlockEntity.class)
abstract class HopperBlockEntityCounterMixin {
    // NeoForge's capability insertion hook runs before the vanilla container lookup.
    @Inject(method = "ejectItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;getAttachedContainer(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/HopperBlockEntity;)Lnet/minecraft/world/Container;"),
            cancellable = true)
    private static void neoforgeCarpet$countIntoWool(Level level, BlockPos pos, HopperBlockEntity hopper,
                                                   CallbackInfoReturnable<Boolean> callback) {
        if (!(level instanceof ServerLevel world) || !NeoForgeCarpet.hopperCountersEnabled()) {
            return;
        }
        BlockState state = hopper.getBlockState();
        if (!state.is(Blocks.HOPPER)) {
            return;
        }
        Direction facing = state.getValue(HopperBlock.FACING);
        BlockPos output = pos.relative(facing);
        if (!world.getChunkSource().hasChunk(
                SectionPos.blockToSectionCoord(output.getX()), SectionPos.blockToSectionCoord(output.getZ()))) {
            return;
        }
        DyeColor color = WoolTool.getWoolColorAtPosition(world, output);
        if (color == null || world.getCapability(Capabilities.ItemHandler.BLOCK, output, facing.getOpposite()) != null) {
            return;
        }

        HopperCounter counter = HopperCounter.getCounter(color);
        boolean counted = false;
        for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
            ItemStack stack = hopper.getItem(slot);
            if (!stack.isEmpty()) {
                counter.add(world.getServer(), stack);
                hopper.setItem(slot, ItemStack.EMPTY);
                counted = true;
            }
        }
        if (counted) {
            callback.setReturnValue(true);
        }
    }
}
