package neoforge_carpet.mixin.compat;

import neoforge_carpet.player.CarpetPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.entity.CarriageContraptionEntity", remap = false)
abstract class CreateCarriageConductorMixin {
    @Redirect(method = "checkConductors", require = 0,
            at = @At(value = "CONSTANT", args = "classValue=net.minecraft.world.entity.player.Player"))
    private boolean neoforgeCarpet$skipManualPassengers(Object passenger, Class<?> playerType) {
        // Create still checks the occupied seat and its allowed directions.
        return playerType.isInstance(passenger)
                && !(passenger instanceof CarpetPlayer bot && bot.isAlive() && !bot.isSpectator());
    }
}
