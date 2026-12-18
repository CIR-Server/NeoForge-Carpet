package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import neoforge_carpet.compat.CreatePipeState;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.FluidTransportBehaviour", remap = false)
abstract class CreateIdlePipeMixin {
    @Unique private boolean carpet$skipSettled;

    // No persisted graph. Check pressure and every connection afresh, after super.tick().
    @Inject(method = "tick", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private void carpet$checkPipe(CallbackInfo ci) {
        var pipe = (FluidTransportBehaviour) (Object) this;
        carpet$skipSettled = CarpetSettings.createBetterFluidNetwork.value()
                && pipe.getWorld() instanceof ServerLevel && !pipe.blockEntity.isVirtual();
        if (!carpet$skipSettled || pipe.phase != FluidTransportBehaviour.UpdatePhase.IDLE) return;
        for (var connection : pipe.interfaces.values()) {
            if (!(connection instanceof CreatePipeState state) || !state.carpet$dryInternal()) return;
        }
        ci.cancel();
    }

    // Keep source discovery, fluid mixing, pressure reversals and endpoint transfer every tick.
    @WrapWithCondition(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/PipeConnection;tickFlowProgress(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private boolean carpet$advance(PipeConnection connection, Level level, BlockPos pos) {
        return !carpet$skipSettled || connection.getClass() != PipeConnection.class
                || !(connection instanceof CreatePipeState state) || !state.carpet$progressSettled();
    }
}
