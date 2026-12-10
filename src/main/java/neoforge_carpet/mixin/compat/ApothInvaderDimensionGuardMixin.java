package neoforge_carpet.mixin.compat;

import neoforge_carpet.rules.compat.ApothInvaderDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the carpet dimension policy before Apotheosis rolls an invader. */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.mobs.ApothMobEvents", remap = false)
abstract class ApothInvaderDimensionGuardMixin {
    @Inject(method = "trySpawnInvader", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$checkDimension(FinalizeSpawnEvent event, Mob mob,
                                                       @Coerce Object context, Player player,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (!ApothInvaderDimensions.allowed(event.getLevel().getLevel().dimension())) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
