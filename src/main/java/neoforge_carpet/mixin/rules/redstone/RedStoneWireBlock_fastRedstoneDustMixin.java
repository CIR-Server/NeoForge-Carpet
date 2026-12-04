// Update entry points adapted from Carpet: NeoForged's RedstoneWireBlock_fastMixin (MIT).
package neoforge_carpet.mixin.rules.redstone;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.rules.r1.R1InteractionRules;
import neoforge_carpet.rules.redstone.RedstoneWirePower;
import neoforge_carpet.rules.redstone.RedstoneWireTurbo;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RedStoneWireBlock.class)
abstract class RedStoneWireBlock_fastRedstoneDustMixin implements RedstoneWirePower {
    @Unique
    private static final String UPDATE_POWER = "Lnet/minecraft/world/level/block/RedStoneWireBlock;updatePowerStrength"
            + "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V";

    @Shadow
    private boolean shouldSignal;

    @Shadow
    private int calculateTargetStrength(Level level, BlockPos pos) {
        throw new AssertionError();
    }

    @Override
    public int carpet$nonWireSignal(Level level, BlockPos pos) {
        boolean previous = shouldSignal;
        shouldSignal = false;
        try {
            return level.getBestNeighborSignal(pos);
        } finally {
            shouldSignal = previous;
        }
    }

    @WrapOperation(method = {"onPlace", "onRemove"}, at = @At(value = "INVOKE", target = UPDATE_POWER))
    private void carpet$updateChangedWire(RedStoneWireBlock wire, Level level, BlockPos pos, BlockState state,
                                          Operation<Void> original) {
        carpet$update(wire, level, pos, state, original, null);
    }

    @WrapOperation(method = "neighborChanged", at = @At(value = "INVOKE", target = UPDATE_POWER))
    private void carpet$updateNotifiedWire(RedStoneWireBlock wire, Level level, BlockPos pos, BlockState state,
                                           Operation<Void> original, @Local(argsOnly = true, ordinal = 1) BlockPos source) {
        carpet$update(wire, level, pos, state, original, source);
    }

    @Unique
    private void carpet$update(RedStoneWireBlock wire, Level level, BlockPos pos, BlockState state,
                               Operation<Void> original, BlockPos source) {
        if (!CarpetSettings.fastRedstoneDust.value() || level.isClientSide
                || R1InteractionRules.fillSkipUpdates() || SableSubLevels.contains(level, pos)) {
            original.call(wire, level, pos, state);
            return;
        }
        boolean previous = shouldSignal;
        int strength;
        try {
            strength = calculateTargetStrength(level, pos);
        } finally {
            shouldSignal = previous;
        }
        RedstoneWireTurbo.update(wire, level, pos, state, source, strength);
    }
}
