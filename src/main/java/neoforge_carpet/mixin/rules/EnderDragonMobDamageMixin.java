package neoforge_carpet.mixin.rules;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderDragon.class)
abstract class EnderDragonMobDamageMixin {
    // Only extend the source check. Keep the dragon's phase, body-part and death logic intact.
    @ModifyExpressionValue(method = "hurt(Lnet/minecraft/world/entity/boss/EnderDragonPart;"
            + "Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;"
                    + "is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean neoforgeCarpet$allowMobDamage(boolean allowed, EnderDragonPart part, DamageSource source, float damage) {
        return allowed || (CarpetSettings.enderDragonMobDamage.value()
                && source.getEntity() instanceof Mob attacker && attacker != (Object) this);
    }
}
