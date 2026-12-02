// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = PistonStructureResolver.class, priority = 420)  // piston push limit is important for carpet
public class PistonStructureResolver_pushLimitMixin
{
    @ModifyConstant(method = "addBlockLine", constant = @Constant(intValue = PistonStructureResolver.MAX_PUSH_DEPTH), expect = 3)
    private int pushLimit(int original)
    {
        return CarpetSettings.pushLimit.value();
    }
}
