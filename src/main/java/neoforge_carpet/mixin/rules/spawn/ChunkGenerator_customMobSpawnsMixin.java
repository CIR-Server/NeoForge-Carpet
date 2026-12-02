// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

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

/**
 * Port of {@code ChunkGenerator_customMobSpawnsMixin}: lets {@code huskSpawningInTemples},
 * {@code shulkerSpawningInEndCities} and {@code piglinsSpawningInBastions} inject Carpet's own
 * structure spawn overrides into {@code ChunkGenerator.getMobsAt}.
 *
 * <p>Upstream injects inside vanilla's structure loop with
 * {@code locals = LocalCapture.CAPTURE_FAILHARD} and captures
 * {@code (Map, Iterator, Map.Entry)}. On this NeoForge 21.1.267 / 1.21.1 runtime the recompiled
 * {@code getMobsAt} has no local-variable-table entry for the synthetic for-each iterator (and its
 * LVT is not slot-ordered), so that capture cannot be reproduced safely. The injection is therefore
 * done at HEAD over the very same {@code StructureManager#getAllStructuresAt} map, which yields the
 * same first-match result: Carpet's override is only consulted for structures it actually defines
 * (desert pyramid / end city / bastion remnant) and returns {@code null} whenever every rule is off,
 * leaving vanilla to finish the method untouched.</p>
 */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGenerator_customMobSpawnsMixin {
    @Inject(method = "getMobsAt", at = @At("HEAD"), cancellable = true)
    private void carpet$customMobSpawns(Holder<Biome> biome, StructureManager structureManager,
                                        MobCategory category, BlockPos pos,
                                        CallbackInfoReturnable<WeightedRandomList<MobSpawnSettings.SpawnerData>> cir) {
        if (structureManager == null) {
            return;
        }
        Map<Structure, LongSet> structures = structureManager.getAllStructuresAt(pos);
        if (structures == null || structures.isEmpty()) {
            return;
        }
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
