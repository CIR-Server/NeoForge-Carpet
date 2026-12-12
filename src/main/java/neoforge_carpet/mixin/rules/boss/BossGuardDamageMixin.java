package neoforge_carpet.mixin.rules.boss;

import java.util.Stack;
import neoforge_carpet.rules.boss.BossCombatHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class BossGuardDamageMixin {
    @Shadow
    protected Stack<DamageContainer> damageContainers;

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V",
                    shift = At.Shift.AFTER))
    private void neoforgeCarpet$resolveBossHealthLoss(DamageSource source, float amount, CallbackInfo callback) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (BossCombatHandler.isProtected(entity)) {
            BossCombatHandler.applyFinalDamage(entity, source, this.damageContainers.peek());
        }
    }

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/CommonHooks;onLivingDamagePost(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)V",
                    shift = At.Shift.AFTER))
    private void neoforgeCarpet$finishBossHealthLoss(DamageSource source, float amount, CallbackInfo callback) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (BossCombatHandler.isProtected(entity)) {
            BossCombatHandler.afterDamage(entity, this.damageContainers.peek());
        }
    }
}
