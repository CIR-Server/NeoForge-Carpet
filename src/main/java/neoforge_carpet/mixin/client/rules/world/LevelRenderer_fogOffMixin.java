// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Client-only. The value comes from the server through ClientRuleCache, because the authoritative
// fogOff setting lives in the server config and a remote client cannot read it locally.
package neoforge_carpet.mixin.client.rules.world;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = LevelRenderer.class, priority = 69420)
public class LevelRenderer_fogOffMixin {
    private static boolean neoforgeCarpet$enabled() {
        if (Minecraft.getInstance().hasSingleplayerServer()) {
            return CarpetSettings.fogOff.value();
        }
        return ClientRuleCache.bool("fogOff", false);
    }

    private static boolean neoforgeCarpet$darkDimension() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return false;
        }
        return minecraft.level.dimension() == Level.NETHER || minecraft.level.dimension() == Level.END;
    }

    /** Removes the "thick fog" flag the dimension uses at the bottom of the Nether. */
    @Redirect(method = "renderLevel", require = 0, expect = 0, at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;isFoggyAt(II)Z"
    ))
    private boolean neoforgeCarpet$thickFog(DimensionSpecialEffects effects, int x, int z) {
        return !neoforgeCarpet$enabled() && effects.isFoggyAt(x, z);
    }

    /**
     * The actual fog removal: vanilla still fades terrain into the dimension's fog colour even
     * when thickFog is false. Replacing setupFog with setupNoFog in the Nether/End removes that
     * fade while leaving the overworld untouched.
     */
    @Redirect(method = "renderLevel", require = 0, expect = 0, at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/FogRenderer;setupFog(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/FogRenderer$FogMode;FZF)V"
    ))
    private static void neoforgeCarpet$setupFog(Camera camera, FogRenderer.FogMode mode, float viewDistance,
                                                boolean thickFog, float partialTick) {
        if (neoforgeCarpet$enabled() && neoforgeCarpet$darkDimension()) {
            FogRenderer.setupNoFog();
            return;
        }
        FogRenderer.setupFog(camera, mode, viewDistance, thickFog, partialTick);
    }
}
