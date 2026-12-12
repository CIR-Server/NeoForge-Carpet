// Adapted from Create CIR Addition, CC BY-SA 4.0. See NOTICE.md.
package neoforge_carpet.mixin.compat;

import neoforge_carpet.rules.boss.BossCombatHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.affix.effect.ExecutingAffix", remap = false)
abstract class ApothBossGuardExecutingMixin {
    @Inject(method = "doPostAttack(Ldev/shadowsoffire/apotheosis/affix/AffixInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE",
                    target = "Ldev/shadowsoffire/apotheosis/mixin/LivingEntityInvoker;callCheckTotemDeathProtection(Lnet/minecraft/world/damagesource/DamageSource;)Z"),
            cancellable = true, require = 0)
    private void neoforgeCarpet$blockExecution(@Coerce Object affix, LivingEntity attacker, Entity target,
                                              CallbackInfo callback) {
        if (target instanceof LivingEntity boss && BossCombatHandler.isProtected(boss)) {
            BossCombatHandler.notifyExecutionBlocked(attacker);
            callback.cancel();
        }
    }
}
