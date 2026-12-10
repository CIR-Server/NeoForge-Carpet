// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.api.FertilizableCoral;

import neoforge_carpet.rules.medium.MediumRulesSpawn;
import net.minecraft.world.level.block.CoralFanBlock;
import org.spongepowered.asm.mixin.Mixin;

/**
 * renewableCoral (EXPANDED only): coral fans additionally become bonemealable, which is the wider
 * half of the rule. Logic lives in {@link FertilizableCoral}.
 */
@Mixin(CoralFanBlock.class)
public class CoralFanBlock_renewableCoralMixin implements FertilizableCoral {
    @Override
    public boolean isEnabled() {
        return MediumRulesSpawn.renewableCoralFans();
    }
}
