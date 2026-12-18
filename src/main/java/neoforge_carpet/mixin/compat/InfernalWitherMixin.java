package neoforge_carpet.mixin.compat;

import neoforge_carpet.api.InfernalBossLink;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WitherBoss.class)
abstract class InfernalWitherMixin {
    @Shadow @Final private ServerBossEvent bossEvent;

    @Inject(method = "startSeenByPlayer", at = @At("HEAD"))
    private void neoforgeCarpet$watch(CallbackInfo ci) {
        ((InfernalBossLink) bossEvent).neoforgeCarpet$bindInfernalBoss((WitherBoss) (Object) this);
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void neoforgeCarpet$refresh(CallbackInfo ci) {
        var boss = (WitherBoss) (Object) this;
        if (!boss.level().isClientSide && boss.tickCount % 10 == 0 && !bossEvent.getPlayers().isEmpty()) {
            ((InfernalBossLink) bossEvent).neoforgeCarpet$bindInfernalBoss(boss);
        }
    }
}
