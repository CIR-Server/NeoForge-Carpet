package neoforge_carpet.mixin.scarpet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_RELEASED_ITEM;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_SWINGS_HAND;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * Hand swing and item release are fired from the shared LivingEntity funnel so Carpet fake
 * players (whose action pack calls swing/releaseUsingItem directly) behave like real players.
 */
@Mixin(LivingEntity.class)
public abstract class ScarpetLivingEntityPlayerEventsMixin {
    @Shadow public boolean swinging;

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"))
    private void neoforgeCarpet$swingsHand(InteractionHand hand, boolean updateSelf, CallbackInfo ci) {
        // Upstream only reports the first swing of a series while the swing animation runs.
        if (swinging || !PLAYER_SWINGS_HAND.isNeeded()) {
            return;
        }
        if ((Object) this instanceof ServerPlayer player) {
            PLAYER_SWINGS_HAND.onHandAction(player, hand);
        }
    }

    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void neoforgeCarpet$releasesItem(CallbackInfo ci) {
        if (!PLAYER_RELEASED_ITEM.isNeeded() || !((Object) this instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = player.getUseItem();
        if (stack.isEmpty()) {
            return;
        }
        PLAYER_RELEASED_ITEM.onItemAction(player, player.getUsedItemHand(), stack.copy());
    }
}
