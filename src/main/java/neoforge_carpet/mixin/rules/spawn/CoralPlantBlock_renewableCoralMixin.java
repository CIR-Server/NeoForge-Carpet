// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.api.FertilizableCoral;

import neoforge_carpet.rules.medium.MediumRulesSpawn;
import net.minecraft.world.level.block.CoralPlantBlock;
import org.spongepowered.asm.mixin.Mixin;

/**
 * renewableCoral (TRUE / EXPANDED): lets coral plants be bonemealed into coral features.
 * Logic lives in {@link FertilizableCoral}.
 */
@Mixin(CoralPlantBlock.class)
public class CoralPlantBlock_renewableCoralMixin implements FertilizableCoral {
    @Override
    public boolean isEnabled() {
        return MediumRulesSpawn.renewableCoralPlants();
    }
}
