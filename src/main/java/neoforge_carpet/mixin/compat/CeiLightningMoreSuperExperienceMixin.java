package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.Optional;

/**
 * CEI's lightning charge only random-walks a small number of experience blocks.
 * This rule adds a wider cube pass around the actual charge target after the
 * original charge, converting every experience block found there.
 */
@Pseudo
@Mixin(targets = "plus.dragons.createenchantmentindustry.common.fluids.experience.ExperienceLightningCharger",
        remap = false)
abstract class CeiLightningMoreSuperExperienceMixin {
    @Unique private static final ResourceLocation EXPERIENCE_BLOCK = ResourceLocation.fromNamespaceAndPath("create", "experience_block");
    @Unique private static final ResourceLocation SUPER_EXPERIENCE_BLOCK =
            ResourceLocation.fromNamespaceAndPath("create_enchantment_industry", "super_experience_block");

    // CEI has already replaced the strike target by this point. Re-querying it would miss the block.
    // The final return follows the normal random walks. The early return has no target.
    @Inject(method = "charge(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
            at = @At("TAIL"), locals = LocalCapture.CAPTURE_FAILSOFT, require = 0)
    private static void neoforgeCarpet$chargeWider(Level level, BlockPos strike, CallbackInfo ci,
                                                   Optional<BlockPos> selected) {
        if (!CarpetSettings.ceiLightningMoreSuperExperienceBlocks.value() || level.isClientSide
                || selected.isEmpty() || !BuiltInRegistries.BLOCK.containsKey(EXPERIENCE_BLOCK)
                || !BuiltInRegistries.BLOCK.containsKey(SUPER_EXPERIENCE_BLOCK)) {
            return;
        }
        BlockPos target = selected.get();
        Block experience = BuiltInRegistries.BLOCK.get(EXPERIENCE_BLOCK);
        BlockState superState = BuiltInRegistries.BLOCK.get(SUPER_EXPERIENCE_BLOCK).defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(target.offset(-2, -2, -2), target.offset(2, 2, 2))) {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(experience)) {
                level.setBlockAndUpdate(pos.immutable(), superState);
            }
        }
    }
}
