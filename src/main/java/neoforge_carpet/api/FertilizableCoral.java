// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.api;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseCoralPlantTypeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.CoralClawFeature;
import net.minecraft.world.level.levelgen.feature.CoralFeature;
import net.minecraft.world.level.levelgen.feature.CoralMushroomFeature;
import net.minecraft.world.level.levelgen.feature.CoralTreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;

/**
 * Port of {@code carpet.helpers.FertilizableCoral}: shared bonemeal behaviour for the
 * {@code renewableCoral} rule. The concrete coral block mixins only answer {@link #isEnabled()}.
 *
 * <p>Lives next to the spawn rule mixins because this working copy keeps area helpers inside the
 * owning agent's write scope ({@code mixin/rules/spawn/}) rather than adding a shared
 * {@code neoforge_carpet/helpers} package.</p>
 */
public interface FertilizableCoral extends BonemealableBlock {
    /** Whether the rule mode covering this block is enabled. */
    boolean isEnabled();

    @Override
    default boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return isEnabled()
                && state.getValue(BaseCoralPlantTypeBlock.WATERLOGGED)
                && level.getFluidState(pos.above()).is(FluidTags.WATER);
    }

    @Override
    default boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < 0.15D;
    }

    @Override
    default void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        int variant = random.nextInt(3);
        CoralFeature coral = switch (variant) {
            case 0 -> new CoralClawFeature(NoneFeatureConfiguration.CODEC);
            case 1 -> new CoralTreeFeature(NoneFeatureConfiguration.CODEC);
            default -> new CoralMushroomFeature(NoneFeatureConfiguration.CODEC);
        };

        MapColor color = state.getMapColor(level, pos);
        BlockState properBlock = state;
        HolderSet.Named<Block> coralBlocks = level.registryAccess().registryOrThrow(Registries.BLOCK)
                .getTag(BlockTags.CORAL_BLOCKS).orElseThrow();
        for (Holder<Block> block : coralBlocks) {
            properBlock = block.value().defaultBlockState();
            if (properBlock.getMapColor(level, pos) == color) {
                break;
            }
        }
        level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_NONE);

        if (!((CoralFeatureAccess) coral).carpet$growSpecific(level, random, pos, properBlock)) {
            level.setBlock(pos, state, 3);
        } else if (level.random.nextInt(10) == 0) {
            BlockPos randomPos = pos.offset(level.random.nextInt(16) - 8, level.random.nextInt(8),
                    level.random.nextInt(16) - 8);
            if (coralBlocks.contains(level.getBlockState(randomPos).getBlockHolder())) {
                level.setBlock(randomPos, Blocks.WET_SPONGE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
