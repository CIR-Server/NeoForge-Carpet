// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.longs.LongSet;
import neoforge_carpet.rules.medium.MediumRulesSpawn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** Read vanilla's structure references before it tests its own overrides. This keeps Carpet's
 * precedence for overlapping structures without requesting a second chunk or using iterator locals. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGenerator_customMobSpawnsMixin {
    @Inject(method = "getMobsAt", at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;"),
            cancellable = true)
    private void carpet$customMobSpawns(Holder<Biome> biome, StructureManager structureManager,
                                       MobCategory category, BlockPos pos,
                                       CallbackInfoReturnable<WeightedRandomList<MobSpawnSettings.SpawnerData>> cir,
                                       @Local Map<Structure, LongSet> structures) {
        if (structures.isEmpty() || !MediumRulesSpawn.hasStructureOverrides(category)) return;
        for (Map.Entry<Structure, LongSet> entry : structures.entrySet()) {
            WeightedRandomList<MobSpawnSettings.SpawnerData> override = MediumRulesSpawn.structureSpawnOverride(
                    structureManager, entry.getValue(), category, entry.getKey(), pos);
            if (override != null) {
                cir.setReturnValue(override);
                return;
            }
        }
    }
}
