package neoforge_carpet.mixin.rules.ai;

import neoforge_carpet.rules.ai.AnchorChunk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class AnchorVillagerTradeMixin {
    @Inject(method = "rewardTradeXp", at = @At("HEAD"))
    private void carpet$onTrade(MerchantOffer offer, CallbackInfo ci) {
        AnchorChunk.traded((Villager) (Object) this);
    }
}
