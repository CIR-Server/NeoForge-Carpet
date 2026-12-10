package neoforge_carpet.mixin.rules;

import neoforge_carpet.rules.compat.OverstackedPickupWarningRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
abstract class InventoryOverstackWarningMixin {
    @Shadow
    @Final
    public Player player;

    @Inject(method = "setChanged", at = @At("RETURN"))
    private void neoforgeCarpet$checkOverstacked(CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            OverstackedPickupWarningRules.check(serverPlayer);
        }
    }
}
