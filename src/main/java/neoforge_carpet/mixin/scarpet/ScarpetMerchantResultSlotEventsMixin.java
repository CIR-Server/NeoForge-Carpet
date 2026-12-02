package neoforge_carpet.mixin.scarpet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_TRADES;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * Container level, so real players and fake players trading share this path.
 */
@Mixin(MerchantResultSlot.class)
public abstract class ScarpetMerchantResultSlotEventsMixin {
    @Shadow @Final private Merchant merchant;
    @Shadow @Final private MerchantContainer slots;

    @Inject(method = "onTake", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/trading/Merchant;notifyTrade(Lnet/minecraft/world/item/trading/MerchantOffer;)V"
    ))
    private void neoforgeCarpet$trades(Player player, ItemStack stack, CallbackInfo ci) {
        if (!PLAYER_TRADES.isNeeded() || player.level().isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        PLAYER_TRADES.onTrade(serverPlayer, merchant, slots.getActiveOffer());
    }
}
