// Adapted from Fabric Carpet's PistonMovingBlockEntity_movableBEMixin (MIT).
package neoforge_carpet.mixin.rules.piston;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.piston.PistonBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonMovingBlockEntity.class)
abstract class PistonMovingBlockEntity_movableBlockEntitiesMixin implements PistonBlockEntities.Carrier {
    @Unique
    private static final String SET_BLOCK = "Lnet/minecraft/world/level/Level;setBlock"
            + "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z";

    @Unique
    private CompoundTag carpet$carriedData;

    @Override
    public CompoundTag carpet$getCarriedData() {
        return carpet$carriedData;
    }

    @Override
    public void carpet$setCarriedData(CompoundTag data) {
        carpet$carriedData = data;
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void carpet$saveCarriedData(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (carpet$carriedData != null) {
            tag.put(PistonBlockEntities.CARRIED_DATA, carpet$carriedData);
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void carpet$loadCarriedData(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        carpet$carriedData = tag.contains(PistonBlockEntities.CARRIED_DATA, Tag.TAG_COMPOUND)
                ? tag.getCompound(PistonBlockEntities.CARRIED_DATA) : null;
    }

    @Inject(method = "getUpdateTag", at = @At("RETURN"))
    private void carpet$omitPrivateInventory(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        cir.getReturnValue().remove(PistonBlockEntities.CARRIED_DATA);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = SET_BLOCK))
    private static boolean carpet$finishMove(Level level, BlockPos pos, BlockState state, int flags,
                                              Operation<Boolean> original, @Local(argsOnly = true) PistonMovingBlockEntity mover) {
        return carpet$placeCarriedBlock(level, pos, state, flags, original, (PistonBlockEntities.Carrier) mover);
    }

    @WrapOperation(method = "finalTick", at = @At(value = "INVOKE", target = SET_BLOCK))
    private boolean carpet$finishMoveEarly(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (carpet$carriedData != null && state.isAir()) {
            // As in the normal tick path, unsupported blocks must exist with their data before they break.
            BlockState movedState = ((PistonMovingBlockEntity) (Object) this).getMovedState();
            boolean placed = carpet$placeCarriedBlock(level, pos, movedState, Block.UPDATE_MOVE_BY_PISTON
                    | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_INVISIBLE, original, this);
            if (placed) {
                Block.updateOrDestroy(movedState, state, level, pos, Block.UPDATE_ALL);
            }
            return placed;
        }
        return carpet$placeCarriedBlock(level, pos, state, flags, original, this);
    }

    @Unique
    private static boolean carpet$placeCarriedBlock(Level level, BlockPos pos, BlockState state, int flags,
                                                   Operation<Boolean> original, PistonBlockEntities.Carrier carrier) {
        CompoundTag data = carrier.carpet$getCarriedData();
        if (data == null) {
            return original.call(level, pos, state, flags);
        }
        carrier.carpet$setCarriedData(null);
        BlockState placement = PistonBlockEntities.placementState(state);
        return PistonBlockEntities.restore(level, pos, placement, data, () -> original.call(level, pos, placement, flags));
    }
}
