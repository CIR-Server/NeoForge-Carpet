package neoforge_carpet.mixin.scarpet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_DROPS_ITEM;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_DROPS_STACK;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_FINISHED_USING_ITEM;
import static neoforge_carpet.script.CarpetEventServer.Event.STATISTICS;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * Seams that both real players (packets) and Carpet fake players (action pack) go through:
 * dropping the selected item, finishing an item use, and statistics.
 */
@Mixin(ServerPlayer.class)
public abstract class ScarpetServerPlayerEventsMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$dropsItem(boolean dropStack, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (dropStack) {
            if (PLAYER_DROPS_STACK.isNeeded() && PLAYER_DROPS_STACK.onPlayerEvent(self)) {
                cir.setReturnValue(false);
            }
        } else if (PLAYER_DROPS_ITEM.isNeeded() && PLAYER_DROPS_ITEM.onPlayerEvent(self)) {
            cir.setReturnValue(false);
        }
    }

    // Upstream redirects the Player#completeUsingItem super call; injecting at the head keeps
    // the same "before anything is consumed" ordering and additionally skips the client
    // finished-using feedback packet when the event is cancelled.
    @Inject(method = "completeUsingItem()V", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$finishesUsingItem(CallbackInfo ci) {
        if (!PLAYER_FINISHED_USING_ITEM.isNeeded()) {
            return;
        }
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (self.getUseItem().isEmpty() || !self.isUsingItem()) {
            return;
        }
        if (PLAYER_FINISHED_USING_ITEM.onItemAction(self, self.getUsedItemHand(), self.getUseItem())) {
            ci.cancel();
        }
    }

    @Inject(method = "awardStat(Lnet/minecraft/stats/Stat;I)V", at = @At("HEAD"))
    private void neoforgeCarpet$awardStat(Stat<?> stat, int amount, CallbackInfo ci) {
        if (STATISTICS.isNeeded()) {
            STATISTICS.onPlayerStatistic((ServerPlayer) (Object) this, stat, amount);
        }
    }
}
