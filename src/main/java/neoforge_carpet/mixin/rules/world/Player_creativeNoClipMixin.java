// Adapted from Fabric Carpet 1.4.147 and Carpet: NeoForged 1.0.8 (MIT).
package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.rules.world.CreativeNoClip;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class Player_creativeNoClipMixin {
    @ModifyExpressionValue(method = {"tick", "aiStep", "updatePlayerPose"}, at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z"
    ))
    private boolean neoforgeCarpet$ignoreCollisionWhileFlying(boolean spectator) {
        return spectator || CreativeNoClip.active((Player) (Object) this);
    }
}
