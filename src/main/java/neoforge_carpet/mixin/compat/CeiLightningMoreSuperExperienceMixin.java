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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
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
    private static final ResourceLocation EXPERIENCE_BLOCK = ResourceLocation.fromNamespaceAndPath("create", "experience_block");
    private static final ResourceLocation SUPER_EXPERIENCE_BLOCK =
            ResourceLocation.fromNamespaceAndPath("create_enchantment_industry", "super_experience_block");

    @Inject(method = "charge", at = @At("RETURN"), require = 0)
    private static void neoforgeCarpet$chargeWider(Level level, BlockPos strike, CallbackInfo ci) {
        if (!CarpetSettings.ceiLightningMoreSuperExperienceBlocks.value()
                || level.isClientSide
                || !BuiltInRegistries.BLOCK.containsKey(EXPERIENCE_BLOCK)
                || !BuiltInRegistries.BLOCK.containsKey(SUPER_EXPERIENCE_BLOCK)) {
            return;
        }
        try {
            Method finder = Class.forName(
                            "plus.dragons.createenchantmentindustry.common.fluids.experience.ExperienceLightningCharger")
                    .getMethod("findStrikeTarget", Level.class, BlockPos.class);
            Object value = finder.invoke(null, level, strike);
            if (!(value instanceof Optional<?> optional) || optional.isEmpty()
                    || !(optional.get() instanceof BlockPos target)) {
                return;
            }
            Block experience = BuiltInRegistries.BLOCK.get(EXPERIENCE_BLOCK);
            BlockState superState = BuiltInRegistries.BLOCK.get(SUPER_EXPERIENCE_BLOCK).defaultBlockState();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        cursor.setWithOffset(target, dx, dy, dz);
                        if (level.getBlockState(cursor).is(experience)) {
                            level.setBlockAndUpdate(cursor, superState);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // CEI API changes must not break lightning handling.
        }
    }
}
