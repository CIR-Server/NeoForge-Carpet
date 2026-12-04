package neoforge_carpet.mixin.rules.pvp;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.pvp.PvpRules;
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
        float maximum = PvpRules.finalDamageLimit((Player) (Object) this, container.getSource().getEntity());
        if (damage > maximum) {
            container.setNewDamage(maximum);
            return maximum;
        }
        return damage;
    }
}
