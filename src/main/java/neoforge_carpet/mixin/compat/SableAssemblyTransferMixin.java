package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import dev.ryanhcode.sable.index.SableTags;
import java.util.List;
import neoforge_carpet.compat.DisplayLinks;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.SubLevelAssemblyHelper", remap = false)
abstract class SableAssemblyTransferMixin {
    @WrapMethod(method = "moveBlocks", require = 0)
    private static void carpet$transferLinks(ServerLevel level, AssemblyTransform transform,
                                             Iterable<BlockPos> blocks, Operation<Void> original) {
        List<DisplayLinks.Move> links = CarpetSettings.sablePreserveDisplayLinks.value() && transform.getLevel() == level
                ? DisplayLinks.capture(level, blocks, transform::apply) : List.of();
        original.call(level, transform, blocks);
        DisplayLinks.restore(level, links);
    }

    // moveBlocks saves block entity data before this check. Let Sable remove only these sources silently.
    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"), require = 0)
    private static boolean carpet$silentRemoval(BlockState state, TagKey<Block> tag, Operation<Boolean> original) {
        if (original.call(state, tag)) return true;
        if (tag != SableTags.SILENT_ASSEMBLY_REMOVAL || !CarpetSettings.sablePreventAssemblyDuplication.value()) {
            return false;
        }
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("create")
                && (id.getPath().equals("mechanical_arm") || id.getPath().equals("item_drain"));
    }
}
