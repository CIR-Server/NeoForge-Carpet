package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

/**
 * Makes a hose pulley's drainer regard every fluid as infinite.
 * The guard restricts the override to the hose pulley block entity, not every
 * fluid manipulation behaviour that shares this base class.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour", remap = false)
abstract class CreateHosePulleyInfiniteFluidMixin {
    @Inject(method = "canDrainInfinitely", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$infiniteHoseFluid(Fluid fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!CarpetSettings.createHosePulleyInfiniteFluids.value()) {
            return;
        }
        BlockEntity be = neoforgeCarpet$owner();
        if (be != null && be.getClass().getName()
                .equals("com.simibubi.create.content.fluids.hosePulley.HosePulleyBlockEntity")) {
            cir.setReturnValue(true);
        }
    }

    private BlockEntity neoforgeCarpet$owner() {
        try {
            Field field = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour")
                    .getField("blockEntity");
            Object value = field.get(this);
            return value instanceof BlockEntity blockEntity ? blockEntity : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
