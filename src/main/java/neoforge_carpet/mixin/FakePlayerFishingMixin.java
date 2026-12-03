package neoforge_carpet.mixin;

import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FishingHook.class)
abstract class FakePlayerFishingMixin {
    @Shadow @Final private static EntityDataAccessor<Boolean> DATA_BITING;

    @Inject(method = "onSyncedDataUpdated", at = @At("TAIL"))
    private void neoforgeCarpet$onFishingBite(EntityDataAccessor<?> key, CallbackInfo ci) {
        FishingHook hook = (FishingHook) (Object) this;
        if (DATA_BITING.equals(key) && hook.getPlayerOwner() instanceof CarpetPlayer bot
                && hook.getEntityData().get(DATA_BITING)) {
            bot.onFishingBite(hook);
        }
    }
}
