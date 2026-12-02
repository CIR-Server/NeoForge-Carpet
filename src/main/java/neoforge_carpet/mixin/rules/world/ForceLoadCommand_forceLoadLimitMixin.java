// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.commands.ForceLoadCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ForceLoadCommand.class)
public class ForceLoadCommand_forceLoadLimitMixin
{
    @ModifyConstant(method = "changeForceLoad", constant = @Constant(longValue = 256L))
    private static long forceloadLimit(long original)
    {
        return CarpetSettings.forceloadLimit.value();
    }

    @ModifyConstant(method = "changeForceLoad", constant = @Constant(intValue = 256))
    private static int forceloadLimitError(int original)
    {
        return CarpetSettings.forceloadLimit.value();
    }
}
