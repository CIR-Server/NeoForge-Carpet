package neoforge_carpet.mixin.rules.ai;

import neoforge_carpet.rules.ai.AnchorChunk;
import java.util.List;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PiglinAi.class)
abstract class AnchorPiglinTradeMixin {
    @Inject(method = "getBarterResponseItems", at = @At("HEAD"))
    private static void carpet$onBarter(Piglin piglin, CallbackInfoReturnable<List<ItemStack>> result) {
        AnchorChunk.traded(piglin);
    }
}
