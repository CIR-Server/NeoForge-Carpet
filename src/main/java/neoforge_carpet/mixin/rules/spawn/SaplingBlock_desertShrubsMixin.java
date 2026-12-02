// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * desertShrubs: saplings grown inside desert pyramid biomes (no water within 4 blocks) turn into a
 * dead bush instead of a tree, so the tree-capped pyramid roofs stop being buildable.
 */
@Mixin(SaplingBlock.class)
public abstract class SaplingBlock_desertShrubsMixin {
    @Inject(method = "advanceTree", at = @At(value = "INVOKE", shift = At.Shift.BEFORE,
            target = "Lnet/minecraft/world/level/block/grower/TreeGrower;growTree(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)Z"),
            cancellable = true)
    private void carpet$desertShrubs(ServerLevel level, BlockPos pos, BlockState state, RandomSource random,
                                     CallbackInfo ci) {
        if (CarpetSettings.desertShrubs.value()
                && level.getBiome(pos).is(BiomeTags.HAS_DESERT_PYRAMID)
                && !carpet$nearWater(level, pos)) {
            level.setBlock(pos, Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_ALL);
            ci.cancel();
        }
    }

    @Unique
    private static boolean carpet$nearWater(LevelAccessor level, BlockPos pos) {
        for (BlockPos cursor : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, 1, 4))) {
            if (level.getFluidState(cursor).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
