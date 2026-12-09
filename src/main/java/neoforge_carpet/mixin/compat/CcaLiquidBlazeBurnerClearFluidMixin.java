package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/**
 * Clears the liquid blaze burner's tank on the active -> extinguished transition.
 * The last-active flag avoids clearing a tank that merely has fluid but was never lit.
 */
@Pseudo
@Mixin(targets = "com.mrh0.createaddition.blocks.liquid_blaze_burner.LiquidBlazeBurnerBlockEntity", remap = false)
abstract class CcaLiquidBlazeBurnerClearFluidMixin {
    @Unique
    private static Field neoforgeCarpet$activeFuelField;

    @Unique
    private static Field neoforgeCarpet$tankField;

    @Unique
    private boolean neoforgeCarpet$lastActive;

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void neoforgeCarpet$clearOnExtinguish(CallbackInfo ci) {
        if (!neoforgeCarpet$init(this.getClass())) {
            return;
        }
        try {
            Object fuel = neoforgeCarpet$activeFuelField.get(this);
            boolean active = fuel != null && !fuel.toString().equals("NONE");
            if (!active && neoforgeCarpet$lastActive
                    && CarpetSettings.ccaBlazeClearFluidOnExtinguish.value()) {
                Object tank = neoforgeCarpet$tankField.get(this);
                if (tank instanceof IFluidHandler handler) {
                    handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                }
            }
            neoforgeCarpet$lastActive = active;
        } catch (IllegalAccessException ignored) {
        }
    }

    @Unique
    private static synchronized boolean neoforgeCarpet$init(Class<?> owner) {
        if (neoforgeCarpet$activeFuelField != null && neoforgeCarpet$tankField != null) {
            return true;
        }
        try {
            Field active = owner.getDeclaredField("activeFuel");
            Field tank = owner.getDeclaredField("tankInventory");
            active.setAccessible(true);
            tank.setAccessible(true);
            neoforgeCarpet$activeFuelField = active;
            neoforgeCarpet$tankField = tank;
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }
}
