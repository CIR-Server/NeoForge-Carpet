package neoforge_carpet.mixin.rules.piston;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import neoforge_carpet.rules.piston.PistonBlockEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MovingPistonBlock.class)
abstract class MovingPistonBlock_movableBlockEntitiesMixin {
    @WrapOperation(method = "getDrops", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getDrops"
                    + "(Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)Ljava/util/List;"))
    private List<ItemStack> carpet$includeCarriedLoot(BlockState movedState, LootParams.Builder loot,
                                                      Operation<List<ItemStack>> original, @Local PistonMovingBlockEntity mover) {
        CompoundTag data = ((PistonBlockEntities.Carrier) mover).carpet$getCarriedData();
        if (data == null) {
            return original.call(movedState, loot);
        }
        BlockEntity carried = PistonBlockEntities.forLoot(loot.getLevel(), mover, data);
        if (carried == null) {
            return original.call(movedState, loot);
        }
        BlockEntity previous = loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        loot.withParameter(LootContextParams.BLOCK_ENTITY, carried);
        try {
            return original.call(movedState, loot);
        } finally {
            loot.withOptionalParameter(LootContextParams.BLOCK_ENTITY, previous);
        }
    }

    @WrapOperation(method = "onRemove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;finalTick()V"))
    private void carpet$spillInterruptedContainer(PistonMovingBlockEntity mover, Operation<Void> original) {
        PistonBlockEntities.Carrier carrier = (PistonBlockEntities.Carrier) mover;
        CompoundTag data = carrier.carpet$getCarriedData();
        if (data != null && mover.getLevel() instanceof ServerLevel level) {
            carrier.carpet$setCarriedData(null);
            PistonBlockEntities.dropContents(level, mover, data);
        }
        original.call(mover);
    }
}
