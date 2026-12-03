package neoforge_carpet.mixin.rules.pvp;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(Player.class)
abstract class PlayerFinalDamageMixin {
    @WrapOperation(method = "actuallyHurt",
            slice = @Slice(from = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/damagesource/DamageContainer;getReduction(Lnet/neoforged/neoforge/common/damagesource/DamageContainer$Reduction;)F",
                    remap = false)),
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/common/damagesource/DamageContainer;getNewDamage()F", remap = false))
    private float neoforgeCarpet$limitFinalPvpDamage(DamageContainer container, Operation<Float> original) {
        float damage = original.call(container);
        if ((Object) this instanceof ServerPlayer victim
                && container.getSource().getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            String limit = CarpetSettings.limitedPVPDamage.value();
            if (!limit.equals("false")) {
                int maximum = Integer.parseInt(limit);
                if (damage > maximum) {
                    container.setNewDamage(maximum);
                    return maximum;
                }
            }
        }
        return damage;
    }
}
