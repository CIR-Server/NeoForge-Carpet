// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * antiCheatDisabled: lets a dedicated-server player deploy an elytra even when the client's
 * {@code startFallFlying} packet was rejected (e.g. after a laggy jump). Rule off = vanilla.
 */
@Mixin(Player.class)
public abstract class Player_antiCheatDisabledMixin {
    @Shadow
    public abstract ItemStack getItemBySlot(EquipmentSlot equipmentSlot);

    @Shadow
    public abstract void startFallFlying();

    @Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
    private void allowDeploys(CallbackInfoReturnable<Boolean> cir) {
        if (CarpetSettings.antiCheatDisabled.value()
                && (Object) this instanceof ServerPlayer serverPlayer
                && serverPlayer.getServer() != null
                && serverPlayer.getServer().isDedicatedServer()) {
            ItemStack chest = getItemBySlot(EquipmentSlot.CHEST);
            if (chest.getItem() == Items.ELYTRA && ElytraItem.isFlyEnabled(chest)) {
                startFallFlying();
                cir.setReturnValue(true);
            }
        }
    }
}
