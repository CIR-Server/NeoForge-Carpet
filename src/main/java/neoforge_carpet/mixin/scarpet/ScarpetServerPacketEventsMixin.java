package neoforge_carpet.mixin.scarpet;

import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_CHOOSES_RECIPE;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_COMMAND;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_DEPLOYS_ELYTRA;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_ESCAPES_SLEEP;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_RIDES;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_SWITCHES_SLOT;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_WAKES_UP;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * Events that only exist as a client request and have no shared server-side seam
 * (elytra deploy, bed wake up / escape, hotbar switch, recipe book, command).
 * Fake players never emit these packets, so these are real-player only.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ScarpetServerPacketEventsMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePlayerInput", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;setPlayerInput(FFZZ)V"))
    private void neoforgeCarpet$mountControls(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        if (PLAYER_RIDES.isNeeded()
                && (packet.getXxa() != 0 || packet.getZza() != 0 || packet.isJumping() || packet.isShiftKeyDown())) {
            PLAYER_RIDES.onMountControls(player, packet.getXxa(), packet.getZza(), packet.isJumping(), packet.isShiftKeyDown());
        }
    }

    @Inject(method = "handlePlayerCommand", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;tryToStartFallFlying()Z"
    ))
    private void neoforgeCarpet$deploysElytra(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        if (PLAYER_DEPLOYS_ELYTRA.isNeeded()) {
            PLAYER_DEPLOYS_ELYTRA.onPlayerEvent(player);
        }
    }

    @Inject(method = "handlePlayerCommand", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;isSleeping()Z"
    ))
    private void neoforgeCarpet$wakesUp(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        if (player.isSleeping()) {
            if (PLAYER_WAKES_UP.isNeeded()) {
                PLAYER_WAKES_UP.onPlayerEvent(player);
            }
        } else if (PLAYER_ESCAPES_SLEEP.isNeeded()) {
            PLAYER_ESCAPES_SLEEP.onPlayerEvent(player);
        }
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"))
    private void neoforgeCarpet$switchesSlot(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        if (PLAYER_SWITCHES_SLOT.isNeeded() && player.getServer() != null && player.getServer().isSameThread()) {
            PLAYER_SWITCHES_SLOT.onSlotSwitch(player, player.getInventory().selected, packet.getSlot());
        }
    }

    @Inject(method = "handlePlaceRecipe", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"
    ), cancellable = true)
    private void neoforgeCarpet$choosesRecipe(ServerboundPlaceRecipePacket packet, CallbackInfo ci) {
        if (PLAYER_CHOOSES_RECIPE.isNeeded()
                && PLAYER_CHOOSES_RECIPE.onRecipeSelected(player, packet.getRecipe(), packet.isShiftDown())) {
            ci.cancel();
        }
    }

    @Inject(method = "handleChatCommand", at = @At("HEAD"))
    private void neoforgeCarpet$command(ServerboundChatCommandPacket packet, CallbackInfo ci) {
        if (PLAYER_COMMAND.isNeeded()) {
            PLAYER_COMMAND.onPlayerMessage(player, packet.command());
        }
    }

    // Beyond upstream 1.0.8: commands with signable arguments (eg. /msg, /me) are sent as a
    // signed command packet and would otherwise never reach player_command.
    @Inject(method = "handleSignedChatCommand", at = @At("HEAD"))
    private void neoforgeCarpet$signedCommand(ServerboundChatCommandSignedPacket packet, CallbackInfo ci) {
        if (PLAYER_COMMAND.isNeeded()) {
            PLAYER_COMMAND.onPlayerMessage(player, packet.command());
        }
    }
}
