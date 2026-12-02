// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.rules.medium;

import it.unimi.dsi.fastutil.longs.LongSet;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.IEventBus;
import org.apache.commons.lang3.tuple.Pair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Medium rules around spawning, loot and mob behaviour.
 *
 * <p>Every rule in this area is evaluated live from {@link CarpetSettings} at the point where the
 * vanilla code path runs (see {@code neoforge_carpet.mixin.rules.spawn.*}), so there is no world or
 * blob state to mutate on start-up. This class only owns the structure spawn-override table that
 * {@code huskSpawningInTemples}, {@code shulkerSpawningInEndCities} and {@code piglinsSpawningInBastions}
 * feed into {@code ChunkGenerator.getMobsAt}.</p>
 */
public final class MediumRulesSpawn {
    /** Carpet's own structure spawn overrides, keyed by (mob category, structure). */
    private static final Map<Pair<MobCategory, ResourceKey<Structure>>, Pair<BooleanSupplier, StructureSpawnOverride>>
            STRUCTURE_SPAWN_OVERRIDES = buildStructureSpawnOverrides();

    private MediumRulesSpawn() {
    }

    public static void register(IEventBus bus) {
        // No NeoForge events are needed: all of these rules are read live inside their mixins so
        // that a plain `/carpet <rule>` toggle takes effect immediately (an event registered at
        // start-up would bake the value in and break that).
    }

    public static void applyStartup(MinecraftServer server) {
        // Every rule in this area is live-read from CarpetSettings inside its mixin, so a server
        // start has no world or blob state to mutate. Touching the table guarantees it initialised
        // correctly before the first mob spawn request and surfaces a data problem early.
        if (STRUCTURE_SPAWN_OVERRIDES.isEmpty()) {
            throw new IllegalStateException("Carpet structure spawn overrides failed to initialise");
        }
    }

    public static void clear() {
        // No per-server state: the override table is immutable and rule values live in CarpetSettings.
    }

    // ---- structure spawn overrides (huskSpawningInTemples / shulkerSpawningInEndCities / piglinsSpawningInBastions) ----

    private static Map<Pair<MobCategory, ResourceKey<Structure>>, Pair<BooleanSupplier, StructureSpawnOverride>>
            buildStructureSpawnOverrides() {
        Map<Pair<MobCategory, ResourceKey<Structure>>, Pair<BooleanSupplier, StructureSpawnOverride>> overrides =
                new HashMap<>();
        addOverride(overrides, () -> CarpetSettings.huskSpawningInTemples.value(), MobCategory.MONSTER,
                BuiltinStructures.DESERT_PYRAMID, StructureSpawnOverride.BoundingBoxType.STRUCTURE,
                WeightedRandomList.create(new MobSpawnSettings.SpawnerData(EntityType.HUSK, 1, 1, 1)));
        addOverride(overrides, () -> CarpetSettings.shulkerSpawningInEndCities.value(), MobCategory.MONSTER,
                BuiltinStructures.END_CITY, StructureSpawnOverride.BoundingBoxType.PIECE,
                WeightedRandomList.create(new MobSpawnSettings.SpawnerData(EntityType.SHULKER, 10, 4, 4)));
        addOverride(overrides, () -> CarpetSettings.piglinsSpawningInBastions.value(), MobCategory.MONSTER,
                BuiltinStructures.BASTION_REMNANT, StructureSpawnOverride.BoundingBoxType.PIECE,
                WeightedRandomList.create(
                        new MobSpawnSettings.SpawnerData(EntityType.PIGLIN_BRUTE, 5, 1, 2),
                        new MobSpawnSettings.SpawnerData(EntityType.PIGLIN, 10, 2, 4),
                        new MobSpawnSettings.SpawnerData(EntityType.HOGLIN, 2, 1, 2)));
        return Map.copyOf(overrides);
    }

    private static void addOverride(
            Map<Pair<MobCategory, ResourceKey<Structure>>, Pair<BooleanSupplier, StructureSpawnOverride>> target,
            BooleanSupplier when, MobCategory category, ResourceKey<Structure> structure,
            StructureSpawnOverride.BoundingBoxType boundingBoxType,
            WeightedRandomList<MobSpawnSettings.SpawnerData> spawns) {
        target.put(Pair.of(category, structure),
                Pair.of(when, new StructureSpawnOverride(boundingBoxType, spawns)));
    }

    /**
     * Port of {@code carpet.utils.SpawnOverrides#test}: returns Carpet's spawn list for the given
     * structure, or {@code null} when no rule claims it (the caller then keeps vanilla behaviour).
     */
    public static WeightedRandomList<MobSpawnSettings.SpawnerData> structureSpawnOverride(
            StructureManager structureManager, LongSet structureReferences, MobCategory category,
            Structure structure, BlockPos pos) {
        ResourceLocation id = structureManager.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        if (id == null) {
            return null;
        }
        ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, id);
        Pair<BooleanSupplier, StructureSpawnOverride> spawnData = STRUCTURE_SPAWN_OVERRIDES.get(Pair.of(category, key));
        if (spawnData == null || !spawnData.getKey().getAsBoolean()) {
            return null;
        }
        StructureSpawnOverride override = spawnData.getRight();
        if (override.boundingBox() == StructureSpawnOverride.BoundingBoxType.STRUCTURE) {
            if (structureManager.getStructureAt(pos, structure).isValid()) {
                return override.spawns();
            }
        } else {
            List<StructureStart> starts = new ArrayList<>(1);
            structureManager.fillStartsForStructure(structure, structureReferences, starts::add);
            for (StructureStart start : starts) {
                if (start != null && start.isValid() && structureManager.structureHasPieceAt(pos, start)) {
                    return override.spawns();
                }
            }
        }
        return null;
    }

    /** Port of {@code carpet.utils.SpawnOverrides#isStructureAtPosition}. */
    public static boolean isInStructure(ServerLevel level, ResourceKey<Structure> structureKey, BlockPos pos) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(structureKey);
        if (structure == null) {
            return false;
        }
        return level.structureManager().getStructureAt(pos, structure).isValid();
    }

    // ---- renewableCoral ("FALSE" / "TRUE" / "EXPANDED") ----

    /** Coral plants and the coral features they grow are renewable in {@code TRUE} and {@code EXPANDED}. */
    public static boolean renewableCoralPlants() {
        String mode = CarpetSettings.renewableCoral.value();
        return "TRUE".equalsIgnoreCase(mode) || "EXPANDED".equalsIgnoreCase(mode);
    }

    /** Coral fans only become bonemealable in {@code EXPANDED}. */
    public static boolean renewableCoralFans() {
        return "EXPANDED".equalsIgnoreCase(CarpetSettings.renewableCoral.value());
    }
}
