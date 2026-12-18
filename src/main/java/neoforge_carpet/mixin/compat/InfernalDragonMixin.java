package neoforge_carpet.mixin.compat;

import neoforge_carpet.api.InfernalBossLink;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndDragonFight.class)
abstract class InfernalDragonMixin {
    @Shadow @Final private ServerBossEvent dragonEvent;

    // This call is inside vanilla's dragonUUID check. Other dragons must not take over the fight.
    @Inject(method = "updateDragon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerBossEvent;setProgress(F)V"))
    private void neoforgeCarpet$update(EnderDragon dragon, CallbackInfo ci) {
        ((InfernalBossLink) dragonEvent).neoforgeCarpet$bindInfernalBoss(dragon);
    }
}
