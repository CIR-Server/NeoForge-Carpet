package neoforge_carpet.mixin.compat;

import neoforge_carpet.rules.pvp.PvpRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.logic.railgun.OverloadExecutionService", remap = false)
abstract class Ae2ltExecutionDamageMixin {
    @Shadow
    private static void applyOrdinaryDamage(LivingEntity target, DamageSource source, float damage) {
        throw new AssertionError();
    }

    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$checkPvpPermission(ServerLevel level, ServerPlayer shooter, ItemStack railgun,
                                                           LivingEntity target, double damage, CallbackInfo ci) {
        if (target instanceof ServerPlayer victim && !victim.canHarmPlayer(shooter)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "onHit", at = @At("STORE"), name = "finalHp", require = 0)
    private static double neoforgeCarpet$capDirectHealthLoss(double health, ServerLevel level, ServerPlayer shooter,
                                                              ItemStack railgun, LivingEntity target, double damage) {
        float limit = PvpRules.finalDamageLimit(target, shooter);
        return Float.isFinite(limit) ? Math.max(health, target.getHealth() - limit) : health;
    }

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoforgeCarpet$limitLethalExecution(LivingEntity target, double damage, DamageSource source,
                                                            boolean forceRemoval, CallbackInfo ci) {
        if (Float.isFinite(PvpRules.finalDamageLimit(target, source.getEntity()))) {
            applyOrdinaryDamage(target, source, (float) Math.min(damage, Float.MAX_VALUE));
            ci.cancel();
        }
    }
}
