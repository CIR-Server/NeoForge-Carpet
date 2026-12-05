package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.rules.scarpet.ScarpetRuleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_COLLIDES_WITH_ENTITY;

/** Carpet: NeoForged 1.0.8 player damage and contact hooks (MIT). */
@Mixin(Player.class)
abstract class ScarpetPlayerDamageAndTouchMixin {
    @Inject(method = "actuallyHurt", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private void neoforgeCarpet$beforeDamage(DamageSource source, float amount, CallbackInfo ci) {
        if (ScarpetRuleEvents.beforeDamage((Player) (Object) this, source, amount)) {
            ci.cancel();
        }
    }

    @Inject(method = "touch", at = @At("HEAD"))
    private void neoforgeCarpet$touch(Entity target, CallbackInfo ci) {
        if (PLAYER_COLLIDES_WITH_ENTITY.isNeeded() && (Object) this instanceof ServerPlayer player) {
            PLAYER_COLLIDES_WITH_ENTITY.onEntityHandAction(player, target, null);
        }
    }
}
