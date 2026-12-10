package neoforge_carpet.mixin.compat;

import neoforge_carpet.rules.compat.ApothInvaderTierGuard;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents Apotheosis from turning a spawn into an invader near Haven-tier players. */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.mobs.ApothMobEvents", remap = false)
abstract class ApothInvaderTierGuardMixin {
    @Inject(method = "trySpawnInvader", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$checkNearbyTier(FinalizeSpawnEvent event, Mob mob,
                                                        @Coerce Object context, Player player,
                                                        CallbackInfoReturnable<Boolean> cir) {
        var level = event.getLevel().getLevel();
        if (ApothInvaderTierGuard.blocked(level, new Vec3(event.getX(), event.getY(), event.getZ()), player)) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }
}
