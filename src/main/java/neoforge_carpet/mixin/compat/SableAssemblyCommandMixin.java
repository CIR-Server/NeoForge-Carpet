package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.physics.chunk.VoxelNeighborhoodState;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Collection;
import neoforge_carpet.compat.StructureLimits;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.command.SableAssembleCommands", remap = false)
abstract class SableAssemblyCommandMixin {
    @WrapOperation(method = {"executeAssembleAreaCommand", "executeAssembleCubeCommand",
            "executeAssembleConnectedCommand", "executeAssembleSphereCommand"}, at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/SubLevelAssemblyHelper;assembleBlocks(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Ljava/lang/Iterable;Ldev/ryanhcode/sable/companion/math/BoundingBox3ic;)Ldev/ryanhcode/sable/sublevel/ServerSubLevel;"), require = 0)
    private static ServerSubLevel carpet$checkAssembly(ServerLevel level, BlockPos anchor, Iterable<BlockPos> blocks,
            BoundingBox3ic bounds, Operation<ServerSubLevel> original,
            @Local(argsOnly = true) CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int max = StructureLimits.limit(CarpetSettings.sableAssemblyBlockLimit.value());
        int size = 0;
        if (max > 0) {
            // Selection commands include air. Count only blocks that can actually move.
            for (BlockPos pos : blocks) {
                if (!level.getBlockState(pos).isAir() && ++size > max) break;
            }
        }
        var failure = StructureLimits.check(level, size, 1, CarpetLanguage.forSource(ctx.getSource()));
        if (failure != null) throw new SimpleCommandExceptionType(failure).create();
        return original.call(level, anchor, blocks, bounds);
    }

    @Inject(method = "shatterBlocks", at = @At("HEAD"), cancellable = true, require = 0)
    private static void carpet$checkShatter(Collection<BlockPos> blocks, ServerLevel level,
                                             CallbackInfoReturnable<Integer> cir) {
        int max = StructureLimits.limit(CarpetSettings.sableMaxActiveStructures.value());
        if (max <= 0) return;
        int free = max - neoforge_carpet.compat.SableAccess.loaded(level);
        // Preflight the whole batch before Sable breaks any non-solid blocks.
        for (BlockPos pos : blocks) {
            if (VoxelNeighborhoodState.isSolid(level, pos, level.getBlockState(pos)) && --free < 0) {
                cir.setReturnValue(0);
                return;
            }
        }
    }

    @Inject(method = "shatterBlockToSubLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private static void carpet$checkSingle(ServerLevel level, BlockPos anchor, CallbackInfoReturnable<Boolean> cir) {
        int max = StructureLimits.limit(CarpetSettings.sableMaxActiveStructures.value());
        if (max > 0 && neoforge_carpet.compat.SableAccess.loaded(level) >= max) cir.setReturnValue(false);
    }
}
