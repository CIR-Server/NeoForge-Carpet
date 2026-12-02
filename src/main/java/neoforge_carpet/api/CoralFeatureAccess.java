// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.api;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Port of {@code carpet.fakes.CoralFeatureInterface}: exposes the protected
 * {@code CoralFeature#placeFeature} so {@link FertilizableCoral} can drive a specific coral feature
 * during bonemeal instead of the vanilla "place a random feature" path.
 */
public interface CoralFeatureAccess {
    boolean carpet$growSpecific(LevelAccessor level, RandomSource random, BlockPos pos, BlockState state);
}
