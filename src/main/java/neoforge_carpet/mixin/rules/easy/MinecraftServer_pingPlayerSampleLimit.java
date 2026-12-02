// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Deviation (documented): 1.21.1 builds the ping player sample in MinecraftServer.buildPlayerStatus
// (Math.min(size, 12)); upstream still patched tickServer with require = 0, which silently never
// matched and left the rule a no-op. The constant is patched where it actually lives, and the
// injection is required so a future mapping change fails loudly instead of shipping a no-op.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(MinecraftServer.class)
abstract class MinecraftServer_pingPlayerSampleLimit {
    @ModifyConstant(method = "buildPlayerStatus", constant = @Constant(intValue = 12),
            require = 1, allow = 1)
    private int neoforgeCarpet$playerSampleLimit(int original) {
        return CarpetSettings.pingPlayerListLimit.value();
    }
}
