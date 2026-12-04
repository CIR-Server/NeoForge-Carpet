// Terrain visibility adapted from Fabric Carpet 1.4.147 and Carpet: NeoForged 1.0.8 (MIT).
package neoforge_carpet.mixin.client.rules.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.rules.world.CreativeNoClip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class LevelRenderer_creativeNoClipMixin {
    // The first spectator check controls terrain visibility when the camera is inside a block.
    @ModifyExpressionValue(method = "renderLevel", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z",
            ordinal = 0
    ))
    private boolean neoforgeCarpet$renderFromInsideTerrain(boolean spectator) {
        LocalPlayer player = Minecraft.getInstance().player;
        return spectator || player != null && player.isCreative() && CreativeNoClip.enabled(player);
    }
}
