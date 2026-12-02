// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.rules.r1.R1InteractionRules;
import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * fillUpdates: structure blocks raise the suppression flag for the duration of the placement when
 * the rule is off, so the whole template is written without neighbour/block updates. The flag is
 * restored to its previous value (not hard-reset to false) so nested placements cannot leak state.
 *
 * <p>Targets the private helper {@code placeStructure(ServerLevel, StructureTemplate)}; the public
 * single-argument {@code placeStructure(ServerLevel)} overload delegates to it, so both entry
 * points are covered. This is a different method from the one used by the structure-block limit
 * mixin, which is owned by another area.</p>
 */
@Mixin(StructureBlockEntity.class)
public abstract class StructureBlockEntity_fillUpdatesMixin {

    @Redirect(method = "placeStructure(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z"
            ))
    private boolean onStructurePlacen(StructureTemplate structure, ServerLevelAccessor level, BlockPos pos,
                                      BlockPos mirrorPos, StructurePlaceSettings settings, RandomSource random, int flags) {
        boolean previous = R1InteractionRules.beginFillSkipUpdates(!CarpetSettings.fillUpdates.value());
        try {
            return structure.placeInWorld(level, pos, mirrorPos, settings, random, flags);
        } finally {
            R1InteractionRules.endFillSkipUpdates(previous);
        }
    }
}
