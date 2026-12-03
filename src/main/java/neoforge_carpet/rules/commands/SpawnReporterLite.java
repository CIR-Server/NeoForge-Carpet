// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.rules.commands;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.ServerMetrics;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only subset of Carpet's {@code SpawnReporter}.
 *
 * <p>Only the informational paths are ported: the "can something spawn here" report
 * used by {@code /spawn list <pos>} and the colored-carpet shortcut, the mobcap dump
 * (delegated to {@link ServerMetrics}) and an aggregate of loaded entities. Spawn
 * tracking, rates, mocking and tests stay with the tracking implementation; this class
 * never stores spawn statistics.</p>
 */
public final class SpawnReporterLite {
    private static final MobCategory[] CACHED_MOB_CATEGORIES = MobCategory.values();

    private SpawnReporterLite() {
    }

    public static MobCategory[] cachedMobCategories() {
        return CACHED_MOB_CATEGORIES;
    }

    /**
     * Mobcap report for one dimension. The numbers, global limits and colours come from
     * the shared {@link ServerMetrics#mobcaps} implementation (the same body used by
     * {@code /carpet mobcaps}); upstream prints one row per category, while ServerMetrics
     * renders the localized category list in one message.
     */
    public static List<Component> mobcaps(ServerLevel level, CarpetLanguage language) {
        return ServerMetrics.mobcaps(level, language);
    }

    /**
     * Aggregate of the entities currently loaded in the dimension, grouped by type.
     * Read-only: it counts what the level already holds and never starts tracking.
     */
    public static List<Component> loadedEntities(ServerLevel level, CarpetLanguage language) {
        Map<EntityType<?>, Integer> counts = new HashMap<>();
        int total = 0;
        for (Entity entity : level.getAllEntities()) {
            counts.merge(entity.getType(), 1, Integer::sum);
            total++;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(language.text("commands.spawn.entities.header",
                level.dimension().location().toString(), Integer.toString(total)));
        counts.entrySet().stream()
                .sorted(Map.Entry.<EntityType<?>, Integer>comparingByValue().reversed()
                        .thenComparing(entry -> entry.getKey().getDescriptionId()))
                .forEach(entry -> lines.add(language.text("commands.spawn.entities.line",
                        entry.getKey().getDescription(), Integer.toString(entry.getValue()))));
        if (counts.isEmpty()) {
            lines.add(language.text("commands.spawn.entities.empty"));
        }
        return lines;
    }

    /** Adapted from Fabric Carpet 1.4.147's SpawnReporter#printEntitiesByType (MIT). */
    public static List<Component> loadedEntities(ServerLevel level, CarpetLanguage language, MobCategory category, boolean all) {
        List<Component> lines = new ArrayList<>();
        lines.add(language.text("commands.spawn.entities.category_header",
                language.string("mobcaps.name." + category.getName(), category.getName())));
        for (Entity entity : level.getAllEntities()) {
            if (entity.getType().getCategory() != category) {
                continue;
            }
            boolean persistent = entity instanceof Mob mob && (mob.isPersistenceRequired() || mob.requiresCustomPersistence());
            if (persistent && !all) {
                continue;
            }
            BlockPos pos = entity.blockPosition();
            String coordinates = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            Component location = Component.literal("[" + coordinates + "]").withStyle(style ->
                    style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tp " + coordinates)));
            lines.add(language.text("commands.spawn.entities.category_line", location, entity.getType().getDescription())
                    .withStyle(persistent ? ChatFormatting.GREEN : ChatFormatting.WHITE));
        }
        if (lines.size() == 1) {
            lines.add(language.text("commands.spawn.entities.empty"));
        }
        return lines;
    }

    /**
     * Port of Carpet's {@code SpawnReporter.report}: proves whether each spawn-list entry
     * of the biome (or nether fortress) can actually spawn at the given position.
     */
    public static List<Component> report(BlockPos pos, ServerLevel level, CarpetLanguage language) {
        List<Component> report = new ArrayList<>();
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        ChunkAccess chunk = level.getChunk(pos);
        int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1;
        Component relative = y == surface
                ? language.text("commands.spawn.list.at_surface")
                : language.text(y >= surface ? "commands.spawn.list.above" : "commands.spawn.list.below",
                        Integer.toString(Mth.abs(y - surface)));
        report.add(language.text("commands.spawn.list.max_y",
                String.format(Locale.ROOT, "%+d", x), String.format(Locale.ROOT, "%+d", z),
                Integer.toString(surface), relative));
        report.add(language.text("commands.spawn.list.spawns"));
        for (MobCategory category : CACHED_MOB_CATEGORIES) {
            String categoryCode = category.name().substring(0, 3);
            List<MobSpawnSettings.SpawnerData> spawnEntries = getSpawnEntries(level,
                    level.structureManager(), level.getChunkSource().getGenerator(), category, pos, level.getBiome(pos));
            if (spawnEntries == null) {
                continue;
            }
            for (MobSpawnSettings.SpawnerData spawnEntry : spawnEntries) {
                if (SpawnPlacements.getPlacementType(spawnEntry.type) == null) {
                    continue; // vanilla bug: entity without a placement type in a spawn list
                }
                boolean canSpawn = SpawnPlacements.isSpawnPositionOk(spawnEntry.type, level, pos);
                int willSpawn = -1;
                boolean fits = false;

                Mob mob;
                try {
                    mob = (Mob) spawnEntry.type.create(level);
                } catch (Exception exception) {
                    NeoForgeCarpet.LOGGER.warn("Exception while creating mob for spawn reporter", exception);
                    return report;
                }

                if (mob != null && canSpawn) {
                    willSpawn = 0;
                    for (int attempt = 0; attempt < 50; ++attempt) {
                        float spawnX = x + 0.5F;
                        float spawnZ = z + 0.5F;
                        mob.moveTo(spawnX, y, spawnZ, level.random.nextFloat() * 360.0F, 0.0F);
                        fits = level.noCollision(mob);
                        EntityType<?> entityType = mob.getType();

                        for (int i = 0; i < 20; ++i) {
                            if (SpawnPlacements.checkSpawnRules(entityType, level, MobSpawnType.NATURAL, pos, level.random)
                                    && SpawnPlacements.isSpawnPositionOk(entityType, level, pos)
                                    && mob.checkSpawnRules(level, MobSpawnType.NATURAL)) {
                                if (entityType == EntityType.OCELOT) {
                                    BlockState below = level.getBlockState(pos.below());
                                    if (pos.getY() < level.getSeaLevel()
                                            || !(below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.LEAVES))) {
                                        continue;
                                    }
                                }
                                willSpawn += 1;
                            }
                        }
                        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()),
                                MobSpawnType.NATURAL, null);
                        // finalizeSpawn can change the hitbox, so re-check the collision.
                        fits = fits && level.noCollision(mob);

                        killEntity(mob);

                        try {
                            mob = (Mob) spawnEntry.type.create(level);
                        } catch (Exception exception) {
                            NeoForgeCarpet.LOGGER.warn("Exception while creating mob for spawn reporter", exception);
                            return report;
                        }
                        if (mob == null) {
                            break;
                        }
                    }
                }

                String mobTypeName = mob == null ? spawnEntry.type.getDescription().getString()
                        : mob.getType().getDescription().getString();
                Component mobName = mob == null ? Component.literal(mobTypeName) : mob.getType().getDescription();
                int clusterSize = mob == null ? 0 : mob.getMaxSpawnClusterSize();
                int weight = spawnEntry.getWeight().asInt();
                MutableComponent line = Component.empty();
                if (canSpawn) {
                    ChatFormatting base = fits && willSpawn > 0 ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
                    line.append(language.text("commands.spawn.list.entry",
                            categoryCode, mobName, Integer.toString(weight),
                            Integer.toString(spawnEntry.minCount), Integer.toString(spawnEntry.maxCount),
                            Integer.toString(clusterSize)).withStyle(base));
                    line.append(language.text("commands.spawn.list.can"));
                    line.append(language.text("commands.spawn.list.yes").withStyle(ChatFormatting.GREEN));
                    line.append(language.text("commands.spawn.list.fit"));
                    line.append(language.text(fits ? "commands.spawn.list.yes" : "commands.spawn.list.no")
                            .withStyle(fits ? ChatFormatting.GREEN : ChatFormatting.RED));
                    line.append(language.text("commands.spawn.list.will"));
                    line.append(language.text("commands.spawn.list.will_value",
                                    String.format(Locale.ROOT, "%.1f%%", willSpawn / 10.0))
                            .withStyle(willSpawn > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
                } else {
                    line.append(language.text("commands.spawn.list.entry",
                            categoryCode, mobName, Integer.toString(weight),
                            Integer.toString(spawnEntry.minCount), Integer.toString(spawnEntry.maxCount),
                            Integer.toString(clusterSize)).withStyle(ChatFormatting.GRAY));
                    line.append(language.text("commands.spawn.list.can"));
                    line.append(language.text("commands.spawn.list.no").withStyle(ChatFormatting.RED));
                }
                report.add(line);
                killEntity(mob);
            }
        }
        return report;
    }

    /**
     * Carpet's {@code SpawnReporter.getSpawnEntries}: the mob list of the biome, or the
     * nether-fortress list when the position is inside fortress bounds.
     */
    private static List<MobSpawnSettings.SpawnerData> getSpawnEntries(ServerLevel level,
                                                                     StructureManager structureManager,
                                                                     ChunkGenerator chunkGenerator,
                                                                     MobCategory category,
                                                                     BlockPos pos,
                                                                     @Nullable Holder<Biome> biome) {
        return NaturalSpawner.isInNetherFortressBounds(pos, level, category, structureManager)
                ? NetherFortressStructure.FORTRESS_ENEMIES.unwrap()
                : chunkGenerator.getMobsAt(biome != null ? biome : level.getBiome(pos),
                        structureManager, category, pos).unwrap();
    }

    /** Carpet's {@code SpawnReporter.killEntity}, used to clean up the probe mobs. */
    public static void killEntity(@Nullable LivingEntity entity) {
        if (entity == null) {
            return;
        }
        if (entity.isPassenger() && entity.getVehicle() != null) {
            entity.getVehicle().discard();
        }
        if (entity.isVehicle()) {
            for (Entity passenger : entity.getPassengers()) {
                passenger.discard();
            }
        }
        if (entity instanceof Ocelot) {
            for (Entity nearby : entity.getCommandSenderWorld().getEntities(entity, entity.getBoundingBox())) {
                nearby.discard();
            }
        }
        entity.discard();
    }
}
