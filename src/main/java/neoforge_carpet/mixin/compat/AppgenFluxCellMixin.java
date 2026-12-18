package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.EnumMap;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "io.github.sapporo1101.appgen.common.blockentities.FluxCellBaseBlockEntity", remap = false)
abstract class AppgenFluxCellMixin {
    @Unique private EnumMap<Direction, BlockCapabilityCache<IEnergyStorage, Direction>> carpet$outputs;

    // Preserve the order, simulation and actual amount of every transfer. Cache only the receiver.
    @WrapOperation(method = "sendFEToAdjacentBlock", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getCapability(Lnet/neoforged/neoforge/capabilities/BlockCapability;Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object carpet$adjacentFE(Level level, BlockCapability<?, ?> capability, BlockPos pos, Object context,
                                   Operation<Object> original) {
        if (!CarpetSettings.appgenBetterFluxCell.value() || !(level instanceof ServerLevel server)
                || capability != Capabilities.EnergyStorage.BLOCK || !(context instanceof Direction side)) {
            carpet$outputs = null;
            return original.call(level, capability, pos, context);
        }
        if (carpet$outputs == null) carpet$outputs = new EnumMap<>(Direction.class);
        var cache = carpet$outputs.get(side);
        if (cache == null || cache.level() != server || !cache.pos().equals(pos)) {
            cache = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, server, pos, side);
            carpet$outputs.put(side, cache);
        }
        return cache.getCapability();
    }
}
