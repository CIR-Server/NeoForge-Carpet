package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.rules.scarpet.ScarpetRuleEvents;
import neoforge_carpet.script.access.LivingEntityInterface;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class ScarpetLivingEntityMixin implements LivingEntityInterface {
    @Shadow protected boolean jumping;
    @Shadow protected abstract void jumpFromGround();

    @Inject(method = "actuallyHurt", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private void neoforgeCarpet$beforeDamage(DamageSource source, float amount, CallbackInfo ci) {
        if (ScarpetRuleEvents.beforeDamage((LivingEntity) (Object) this, source, amount)) {
            ci.cancel();
        }
    }

    @Override
    public boolean isJumpingCM() {
        return jumping;
    }

    @Override
    public void doJumpCM() {
        jumpFromGround();
    }
}
