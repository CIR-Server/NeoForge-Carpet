package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Optional;

/**
 * A straw-fed liquid blaze burner normally drops from SPECIAL to NORMAL and
 * burns for half a capacity after superheat ends. This rule extinguishes it instead.
 * Reflection keeps the optional CC&A classes off the compile-time classpath.
 */
@Pseudo
@Mixin(targets = "com.mrh0.createaddition.blocks.liquid_blaze_burner.LiquidBlazeBurnerBlockEntity", remap = false)
abstract class CcaLiquidBlazeBurnerExtinguishMixin {
    @Unique
    private static Field neoforgeCarpet$activeFuel;

    @Unique
    private static Field neoforgeCarpet$remainingBurnTime;

    @Unique
    private static Field neoforgeCarpet$recipeCache;

    @Unique
    private static Object neoforgeCarpet$special;

    @Unique
    private static Object neoforgeCarpet$none;

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void neoforgeCarpet$extinguishAfterSuperheat(CallbackInfo ci) {
        if (!CarpetSettings.ccaBlazeExtinguishAfterSuperheat.value()) {
            return;
        }
        if (!neoforgeCarpet$init(this.getClass())) {
            return;
        }
        try {
            int remaining = neoforgeCarpet$remainingBurnTime.getInt(this);
            if (neoforgeCarpet$activeFuel.get(this) == neoforgeCarpet$special && remaining <= 1) {
                neoforgeCarpet$activeFuel.set(this, neoforgeCarpet$none);
                neoforgeCarpet$remainingBurnTime.setInt(this, 0);
                // burningTick() runs before the extinguish branch and could refuel from the tank.
                neoforgeCarpet$recipeCache.set(this, Optional.empty());
            }
        } catch (IllegalAccessException ignored) {
        }
    }

    @Unique
    private static synchronized boolean neoforgeCarpet$init(Class<?> owner) {
        if (neoforgeCarpet$activeFuel != null) {
            return true;
        }
        try {
            Class<?> fuelType = Class.forName(
                    "com.mrh0.createaddition.blocks.liquid_blaze_burner.LiquidBlazeBurnerBlockEntity$FuelType");
            Field active = owner.getDeclaredField("activeFuel");
            Field remaining = owner.getDeclaredField("remainingBurnTime");
            Field cache = owner.getDeclaredField("recipeCache");
            active.setAccessible(true);
            remaining.setAccessible(true);
            cache.setAccessible(true);
            neoforgeCarpet$activeFuel = active;
            neoforgeCarpet$remainingBurnTime = remaining;
            neoforgeCarpet$recipeCache = cache;
            neoforgeCarpet$special = Enum.valueOf((Class<? extends Enum>) fuelType, "SPECIAL");
            neoforgeCarpet$none = Enum.valueOf((Class<? extends Enum>) fuelType, "NONE");
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }
}
