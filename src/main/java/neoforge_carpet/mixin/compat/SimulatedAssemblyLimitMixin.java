package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.simulated_team.simulated.mixin.accessor.ControlledContraptionEntityAccessor;
import java.util.Collection;
import java.util.HashSet;
import neoforge_carpet.compat.StructureLimits;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.util.SimAssemblyHelper", remap = false)
abstract class SimulatedAssemblyLimitMixin {
    @Inject(method = "assembleFromSingleBlock", at = @At(value = "INVOKE",
            target = "Ldev/simulated_team/simulated/util/SimAssemblyHelper;disassembleAndAddCreateContraptions(Lnet/minecraft/world/level/Level;Ldev/ryanhcode/sable/companion/math/BoundingBox3ic;Ljava/util/Collection;ZLjava/util/List;)V"), require = 0)
    private static void carpet$checkAssembly(Level level, BlockPos self, BlockPos anchor, boolean includeStart,
            boolean glue, CallbackInfoReturnable<?> cir, @Local(ordinal = 0) Collection<BlockPos> blocks,
            @Local BoundingBox3i bounds) throws AssemblyException {
        if (!(level instanceof ServerLevel server)) return;
        int limit = StructureLimits.limit(CarpetSettings.sableAssemblyBlockLimit.value());
        if (limit == 0 && CarpetSettings.sableMaxActiveStructures.value().equals("false")) return;
        int size = blocks.size();
        if (limit > 0 && size <= limit) {
            // Simulated will unfold these controlled contraptions next. Count the same positions without
            // disassembling anything, so an over-limit attempt leaves the original machine intact.
            AABB region = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX() + 1, bounds.maxY() + 1, bounds.maxZ() + 1).inflate(2);
            var machines = level.getEntitiesOfClass(ControlledContraptionEntity.class, region);
            if (!machines.isEmpty()) {
                var positions = new HashSet<>(blocks);
                for (var machine : machines) {
                    var access = (ControlledContraptionEntityAccessor) machine;
                    if (!positions.contains(access.getControllerPos())) continue;
                    var transform = access.invokeMakeStructureTransform();
                    for (BlockPos part : machine.getContraption().getBlocks().keySet()) {
                        positions.add(transform.apply(part));
                        if (positions.size() > limit) break;
                    }
                    if (positions.size() > limit) break;
                }
                size = positions.size();
            }
        }
        var failure = StructureLimits.check(server, size, 1, CarpetLanguage.serverDefault());
        if (failure != null) throw new AssemblyException(failure);
    }
}
