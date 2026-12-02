package neoforge_carpet.mixin.rules.tripwire;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlowingFluid.class)
abstract class FlowingFluidMixin {
    @WrapOperation(method = "spreadTo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelAccessor;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean neoforgeCarpet$keepDuperWire(LevelAccessor level, BlockPos pos, BlockState fluidBlock, int flags,
            Operation<Boolean> setBlock, @Local(argsOnly = true) BlockState wire,
            @Local(argsOnly = true) Direction direction) {
        if (wire.is(Blocks.TRIPWIRE) && fluidBlock.is(Blocks.WATER) && level instanceof ServerLevel server
                && CarpetSettings.tripwireDupeReintroduced.value() && wire.getValue(TripWireBlock.ATTACHED)
                && neoforgeCarpet$hasTwoWireCircuit(server, pos, wire.getValue(TripWireBlock.DISARMED))) {
            BlockPos feed = pos.relative(direction.getOpposite());
            var water = server.getFluidState(feed).getType();
            if (water == Fluids.WATER || water == Fluids.FLOWING_WATER) {
                // The water has already dropped the string. Retry that fluid tick while its path is open.
                server.scheduleTick(feed, water, water.getTickDelay(server));
                return false;
            }
        }
        return setBlock.call(level, pos, fluidBlock, flags);
    }

    @Unique
    private static boolean neoforgeCarpet$hasTwoWireCircuit(ServerLevel level, BlockPos pos, boolean disarmed) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos otherPos = pos.relative(side);
            BlockState other = level.getBlockState(otherPos);
            if (other.is(Blocks.TRIPWIRE) && other.getValue(TripWireBlock.ATTACHED)
                    && other.getValue(TripWireBlock.DISARMED) != disarmed
                    && neoforgeCarpet$isHook(level.getBlockState(pos.relative(side.getOpposite())), side)
                    && neoforgeCarpet$isHook(level.getBlockState(otherPos.relative(side)), side.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean neoforgeCarpet$isHook(BlockState state, Direction facing) {
        return state.is(Blocks.TRIPWIRE_HOOK) && state.getValue(TripWireHookBlock.FACING) == facing
                && state.getValue(TripWireHookBlock.ATTACHED);
    }
}
