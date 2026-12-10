// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.api.CoralFeatureAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.CoralFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Port of {@code CoralFeature_renewableCoralMixin}: opens {@code placeFeature} for {@link FertilizableCoral}. */
@Mixin(CoralFeature.class)
public abstract class CoralFeature_renewableCoralMixin implements CoralFeatureAccess {
    @Shadow
    protected abstract boolean placeFeature(LevelAccessor level, RandomSource random, BlockPos pos, BlockState state);

    @Override
    public boolean carpet$growSpecific(LevelAccessor level, RandomSource random, BlockPos pos, BlockState state) {
        return this.placeFeature(level, random, pos, state);
    }
}
