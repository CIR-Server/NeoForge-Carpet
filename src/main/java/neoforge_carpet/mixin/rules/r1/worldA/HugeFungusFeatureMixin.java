// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.HugeFungusConfiguration;
import net.minecraft.world.level.levelgen.feature.HugeFungusFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * thickFungusGrowth: lets bonemeal-grown (planted) nether fungi grow the 3x3 stem variant.
 *
 * <p>The {@code thick} flag of {@code placeStem} is the last argument; naturally generated fungi
 * keep their worldgen-rolled flag ({@code TRUE}=all planted fungi thick, {@code RANDOM}=6% like
 * worldgen, {@code FALSE}=vanilla). The expression is upstream's, including its RNG usage: the
 * {@code nextFloat()} roll only happens for planted fungi in {@code RANDOM} mode.</p>
 */
@Mixin(HugeFungusFeature.class)
public class HugeFungusFeatureMixin {

    @ModifyArgs(method = "place", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/feature/HugeFungusFeature;placeStem(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/feature/HugeFungusConfiguration;Lnet/minecraft/core/BlockPos;IZ)V"))
    private void neoforgeCarpet$thickFungusGrowth(Args args) {
        String mode = CarpetSettings.thickFungusGrowth.value();
        boolean natural = !((HugeFungusConfiguration) args.get(2)).planted;
        args.set(5, natural && (boolean) args.get(5)
                || !natural && ("ALL".equals(mode)
                        || "RANDOM".equals(mode) && ((RandomSource) args.get(1)).nextFloat() < 0.06F));
    }
}
