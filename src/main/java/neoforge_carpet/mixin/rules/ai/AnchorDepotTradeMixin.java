package neoforge_carpet.mixin.rules.ai;

import neoforge_carpet.rules.ai.AnchorChunk;
import java.util.List;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Trading Floor 3.0.16 bypasses Merchant.notifyTrade. Only the success branch
// celebrates, even if several offers were tried and the output was full.
@Pseudo
@Mixin(targets = "com.cake.trading_floor.content.trading_depot.TradingDepotBlockEntity", remap = false)
abstract class AnchorDepotTradeMixin {
    @Inject(method = "tryTradeWith", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/npc/Villager;playCelebrateSound()V"), require = 0)
    private void carpet$onDepotTrade(Villager villager, List<?> depots, CallbackInfo ci) {
        AnchorChunk.traded(villager);
    }
}
