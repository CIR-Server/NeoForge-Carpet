// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.rules.r1.R1InteractionRules;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * fillUpdates: {@code StructureTemplate.placeInWorld} skips its per-block {@code blockUpdated}
 * calls and treats the placement as "known shape" while updates are suppressed, which also skips
 * the per-block post-processing pass.
 */
@Mixin(StructureTemplate.class)
public class StructureTemplate_fillUpdatesMixin {

    @Redirect(method = "placeInWorld", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/ServerLevelAccessor;blockUpdated(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V"
    ))
    private void skipUpdateNeighbours(ServerLevelAccessor level, BlockPos pos, Block block) {
        if (!R1InteractionRules.fillSkipUpdates()) {
            level.blockUpdated(pos, block);
        }
    }

    @Redirect(method = "placeInWorld", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;getKnownShape()Z"
    ))
    private boolean skipPostprocess(StructurePlaceSettings settings) {
        return settings.getKnownShape() || R1InteractionRules.fillSkipUpdates();
    }
}
