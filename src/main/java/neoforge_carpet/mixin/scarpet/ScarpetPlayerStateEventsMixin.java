package neoforge_carpet.mixin.scarpet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_STARTS_SNEAKING;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_STARTS_SPRINTING;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_STOPS_SNEAKING;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_STOPS_SPRINTING;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * Upstream fires sneaking/sprinting from the client command packet, which fake players never
 * send. The state setters are the one seam shared by real players and the fake player action
 * pack, and firing only on an actual state change keeps the same "starts/stops" semantics.
 */
@Mixin(Entity.class)
public abstract class ScarpetPlayerStateEventsMixin {
    @Inject(method = "setShiftKeyDown", at = @At("HEAD"))
    private void neoforgeCarpet$sneakState(boolean sneaking, CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer player) || player.isShiftKeyDown() == sneaking) {
            return;
        }
        if (sneaking) {
            if (PLAYER_STARTS_SNEAKING.isNeeded()) {
                PLAYER_STARTS_SNEAKING.onPlayerEvent(player);
            }
        } else if (PLAYER_STOPS_SNEAKING.isNeeded()) {
            PLAYER_STOPS_SNEAKING.onPlayerEvent(player);
        }
    }

    @Inject(method = "setSprinting", at = @At("HEAD"))
    private void neoforgeCarpet$sprintState(boolean sprinting, CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer player) || player.isSprinting() == sprinting) {
            return;
        }
        if (sprinting) {
            if (PLAYER_STARTS_SPRINTING.isNeeded()) {
                PLAYER_STARTS_SPRINTING.onPlayerEvent(player);
            }
        } else if (PLAYER_STOPS_SPRINTING.isNeeded()) {
            PLAYER_STOPS_SPRINTING.onPlayerEvent(player);
        }
    }
}
