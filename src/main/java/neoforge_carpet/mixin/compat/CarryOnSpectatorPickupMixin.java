package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Prevents CarryOn from starting a pickup while the player is a spectator.
 * The target is optional; the mixin is skipped when CarryOn is absent.
 */
@Pseudo
@Mixin(targets = "tschipp.carryon.common.carry.PickupHandler", remap = false)
abstract class CarryOnSpectatorPickupMixin {
    @Inject(method = "tryPickupEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$blockEntityPickup(ServerPlayer player, Entity target,
                                                  Function<Entity, Boolean> callback,
                                                  CallbackInfoReturnable<Boolean> cir) {
        if (CarpetSettings.carryOnSpectatorNoCarry.value() && player.isSpectator()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tryPickUpBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$blockBlockPickup(ServerPlayer player, BlockPos pos, Level level,
                                                 BiFunction<BlockState, BlockPos, Boolean> callback,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (CarpetSettings.carryOnSpectatorNoCarry.value() && player.isSpectator()) {
            cir.setReturnValue(false);
        }
    }
}
