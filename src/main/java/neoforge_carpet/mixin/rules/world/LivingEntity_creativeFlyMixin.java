// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.rules.world.CreativeNoClip;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntity_creativeFlyMixin extends Entity
{
    @Shadow
    protected abstract float getFlyingSpeed();

    public LivingEntity_creativeFlyMixin(EntityType<?> type, Level level)
    {
        super(type, level);
    }

    @ModifyConstant(method = "travel", constant = @Constant(floatValue = 0.91F), expect = 2)
    private float drag(float original)
    {
        float drag = ClientRuleCache.decimal("creativeFlyDrag", CarpetSettings.creativeFlyDrag.value().floatValue());
        if (drag != 0.09F && (Object) this instanceof Player)
        {
            Player self = (Player) (Object) this;
            if (self.getAbilities().flying && !onGround())
            {
                return 1.0F - drag;
            }
        }
        return original;
    }

    @Inject(method = "canUsePortal(Z)Z", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$skipPortalWhileFlying(boolean allowPassengers, CallbackInfoReturnable<Boolean> cir)
    {
        if (CreativeNoClip.active(this))
        {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getFrictionInfluencedSpeed(F)F", at = @At("HEAD"), cancellable = true)
    private void flyingAltSpeed(float slipperiness, CallbackInfoReturnable<Float> cir)
    {
        float speed = ClientRuleCache.decimal("creativeFlySpeed", CarpetSettings.creativeFlySpeed.value().floatValue());
        if (speed != 1.0F && (Object) this instanceof Player)
        {
            Player self = (Player) (Object) this;
            if (self.getAbilities().flying && !onGround())
            {
                cir.setReturnValue(getFlyingSpeed() * speed);
            }
        }
    }
}
