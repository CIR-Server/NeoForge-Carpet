package neoforge_carpet.metrics.lifetime;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.settings.CarpetSettings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import java.lang.StackWalker.StackFrame;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/** Observes entities added during a manual server-side tracking session. */
public final class LifetimeTracker {
    private static final int MAX_ACTIVE = 65_536;
    private static final StackWalker DISCARD_WALKER = StackWalker.getInstance();
    private static Run session;
    private static MinecraftServer filterServer;
    private static LifetimeFilters filters;
    private static long nextSessionId;

    private LifetimeTracker() {
    }

    public enum Removal {
        KILLED(0xF25C75), PLAYER_KILL(0xE8D45C), COMMAND_KILL(0xB8A0FF), OUT_OF_WORLD(0xAA00AA), DEATH(0xD8D8D8),
        CREEPER_EXPLOSION(0xFF5555), STRUCK_BY_LIGHTNING(0x8FD8FF),
        LIGHTNING_STRIKE_END(0xD8E070), CREATE_STRUCTURE_CAPTURE(0x81D5AC),
        DISCARDED(0xAAAAAA), UNLOADED(0x7F8C9D), DIMENSION_CHANGE(0xB18CFF),
        ITEM_EXPIRED(0xD7AA70), ITEM_MERGED(0x69CADE), PLAYER_PICKUP(0x8AF1B0), XP_PICKUP(0x9BF7C8),
        XP_MERGED(0x76D7C4), DESPAWN(0xB8B8B8), CONVERSION(0xD8A6E8), HOPPER(0x9AABBD),
        HOPPER_MINECART(0xA9B8C8),
        CREATE_BELT(0x54BFEA), CREATE_FUNNEL(0xEAB65A), CREATE_CHUTE(0x9EB6D5), CREATE_FAN(0xFF9F62),
        CREATE_CRUSHER(0xE584AB), CREATE_CRUSHER_NO_RECIPE(0xD99CFF), CREATE_CONTRAPTION(0x77DAA4),
        CREATE_PRESS(0xC4B5E3), CREATE_DEPLOYER(0xC49AEC), CREATE_MILLSTONE(0xB4BFCC),
        CREATE_CRAFTER(0xDCD17F), CREATE_BASIN(0x7ADCDA), CREATE_MACHINE(0xA7C7C7),
        CREATE_ADDITION(0xD6B36A), CREATE_ADDITION_MILL(0xC8A85A),
        CREATE_SUPER_GLUE(0x8FD38F), CREATE_CONTRAPTION_ENTITY(0x7EC8C8),
        CEI_SALVAGING(0x9FD8B8), CEI_GRINDSTONE(0xB8C8D8), CEI_OTHER(0x9BCCB7),
        AE2_MATTER_CANNON(0xB86A8A), AE2_OTHER(0x9AA7E8),
        EXPLOSION(0xFF5555), LAVA(0xDC4D28), FIRE(0xFFAA00), CACTUS(0x55FF55), VOID(0xAA00AA),
        COMMAND_CLEANUP(0x9893FF), CIR_MANUAL_CLEANUP(0x71BFFA), CIR_AUTO_CLEANUP(0xF5BE62),
        CIR_FORCE_CLEANUP(0xFF5555), POWER_POINT_PICKUP(0x8AF1B0), POWER_POINT_ABSORBED(0x71D8C8),
        POWER_POINT_EXPIRED(0xD7AA70), POWER_POINT_DESTROYED(0xFF8A8A);

        final int color;

        Removal(int color) {
            this.color = color;
        }
    }

    static Run forServer(MinecraftServer server) {
        Run current = session;
        return current != null && current.server == server ? current : null;
    }

    static LifetimeFilters filters(MinecraftServer server) {
        if (filterServer != server) {
            filterServer = server;
            filters = new LifetimeFilters();
        }
        return filters;
    }

    static void start(MinecraftServer server) {
        if (session != null && session.running) {
            session.stop();
        }
        session = new Run(server, filters(server));
    }

    public static void permissionChanged(String permission) {
        Run current = session;
        if (permission.equals("false") && current != null && current.running) {
            current.stop();
        }
    }

    public static void clear(MinecraftServer server) {
        CreateStructureTracker.clear(server);
        Run current = forServer(server);
        if (current != null) {
            current.stopRecording();
            session = null;
        }
        if (filterServer == server) {
            filterServer = null;
            filters = null;
        }
    }

    private static Run active(Level level) {
        Run current = session;
        return current != null && current.running && level instanceof ServerLevel serverLevel
                && serverLevel.getServer() == current.server && current.server.isSameThread() ? current : null;
    }

    public static void mobFinalizing(FinalizeSpawnEvent event) {
        Run current = active(event.getLevel().getLevel());
        if (current != null && !event.isSpawnCancelled()) {
            current.spawnHints.put(event.getEntity(), new SpawnHint(event.getSpawnType(), null));
        }
    }

    public static void markMobSpawn(Entity entity, SpawnSource source) {
        Run current = active(entity.level());
        if (current != null && entity instanceof Mob mob) {
            current.spawnHints.put(mob, new SpawnHint(null, source));
        }
    }

    public static void itemProjectedFromStructure(Entity entity) {
        Run current = active(entity.level());
        if (current == null || !(entity instanceof ItemEntity) || entity.isAddedToLevel()) {
            return;
        }
        SpawnSource source = SpawnSource.forDrop(false);
        if (source != null && source.name().startsWith("CREATE_")) {
            current.spawnHints.put(entity, new SpawnHint(null, SpawnSource.CREATE_PHYSICAL_STRUCTURE));
        }
    }

    public static void entityJoined(EntityJoinLevelEvent event) {
        CreateStructureTracker.entityJoined(event);
        Run current = active(event.getLevel());
        if (current == null) {
            return;
        }
        Entity entity = event.getEntity();
        SpawnHint hint = current.spawnHints.remove(entity);
        if (event.isCanceled() || event.loadedFromDisk()) {
            return;
        }
        if (entity instanceof Mob mob) {
            if (CarpetSettings.lifeTimeTrackerConsidersMobcap.value()
                    && (mob.getType().getCategory() == MobCategory.MISC
                    || mob.isPersistenceRequired() || mob.requiresCustomPersistence())) {
                return;
            }

            MobSpawnType type = hint == null ? mob.getSpawnType() : hint.type();
            SpawnSource source = hint == null ? null : hint.source();
            if (source == null && (type == null || type != MobSpawnType.NATURAL)) {
                source = SpawnSource.forMobJoin(mob);
            }
            if (type == MobSpawnType.EVENT && mob instanceof Raider raider && raider.getCurrentRaid() != null) {
                source = SpawnSource.RAID;
            } else if (type == MobSpawnType.REINFORCEMENT && mob instanceof Zombie) {
                source = SpawnSource.ZOMBIE_REINFORCEMENT;
            }
            observe(current, event.getLevel(), mob, source == null ? type : null, source);
        } else if (entity instanceof ItemEntity || entity instanceof ExperienceOrb
                || entity instanceof Boat || entity instanceof AbstractMinecart || isPowerPoint(entity)) {
            observe(current, event.getLevel(), entity, null, hint == null ? null : hint.source());
        } else if (entity instanceof LightningBolt) {
            observe(current, event.getLevel(), entity, null, SpawnSource.forLightningJoin());
        } else if (isSuperGlue(entity)) {
            SpawnSource restore = SpawnSource.forContraptionRestore();
            observe(current, event.getLevel(), entity, null,
                    restore == null ? SpawnSource.CREATE_SUPER_GLUE : restore);
        } else if (entity instanceof net.minecraft.world.entity.decoration.Painting) {
            SpawnSource restore = SpawnSource.forContraptionRestore();
            observe(current, event.getLevel(), entity, null,
                    restore == null ? SpawnSource.PAINTING_PLACE : restore);
        } else if (entity instanceof net.minecraft.world.entity.decoration.ItemFrame) {
            SpawnSource restore = SpawnSource.forContraptionRestore();
            observe(current, event.getLevel(), entity, null,
                    restore == null ? SpawnSource.ITEM_FRAME_PLACE : restore);
        } else if (isContraptionEntity(entity)) {
            observe(current, event.getLevel(), entity, null, SpawnSource.CREATE_CONTRAPTION_ENTITY);
        }
    }

    public static void itemProcessedByFan(ItemEntity entity) {
        Level level = entity.level();
        Run current = active(level);
        if (current == null) {
            return;
        }
        finishObservation(current, level, entity, Removal.CREATE_FAN);
        if (!entity.isRemoved() && !entity.getItem().isEmpty()) {
            observe(current, level, entity, null, SpawnSource.CREATE_FAN);
        }
    }

    private static void observe(Run current, Level level, Entity entity, MobSpawnType spawnType,
                                SpawnSource knownSource) {
        if (!current.filters.allows(entity) || current.observations.containsKey(entity.getId())) {
            return;
        }
        if (current.observations.size() >= MAX_ACTIVE) {
            current.skipped++;
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        Stats stats = current.byDimension.computeIfAbsent(dimension, unused -> new HashMap<>())
                .computeIfAbsent(entity.getType(), unused -> new Stats());
        SpawnSource source = knownSource;
        if (source == null && isPowerPoint(entity)) {
            source = SpawnSource.forPowerPointJoin();
        } else if (source == null && (entity instanceof ItemEntity || entity instanceof ExperienceOrb)) {
            source = SpawnSource.forDrop(entity instanceof ExperienceOrb);
        }
        stats.recordStart(spawnType, source);
        Item item = entity instanceof ItemEntity dropped && !dropped.getItem().isEmpty()
                ? dropped.getItem().getItem() : null;
        Stats itemStats = null;
        if (item != null) {
            itemStats = current.itemsByDimension.computeIfAbsent(dimension, unused -> new HashMap<>())
                    .computeIfAbsent(item, unused -> new Stats());
            itemStats.recordStart(null, source);
        }
        long tick = level.getGameTime();
        current.observations.put(entity.getId(), new Observation(dimension, stats, item, itemStats, tick));
        current.trace("spawn", tick, dimension, entity.getType(), item, entity.getId(),
                spawnType == null ? source : spawnType, 0);
    }

    public static void entityLeft(EntityLeaveLevelEvent event) {
        CreateStructureTracker.entityLeft(event);
        Run current = active(event.getLevel());
        if (current != null) {
            finishObservation(current, event.getLevel(), event.getEntity(), null);
        }
    }

    private static void finishObservation(Run current, Level level, Entity entity, Removal explicitReason) {
        Observation observation = current.observations.get(entity.getId());
        if (observation == null || !observation.dimension.equals(level.dimension())) {
            return;
        }
        current.observations.remove(entity.getId());
        Removal reason = explicitReason != null ? explicitReason : observation.reason;
        if (reason == null) {
            reason = defaultRemoval(entity);
        }
        long tick = level.getGameTime();
        long age = Math.max(0, tick - observation.started);
        observation.stats.recordEnd(reason, age);
        if (observation.itemStats != null) {
            observation.itemStats.recordEnd(reason, age);
        }
        current.trace("remove", tick, observation.dimension, entity.getType(), observation.item, entity.getId(), reason, age);
    }

    public static void markRemoval(Entity entity, Removal reason) {
        markObservation(entity, reason);
    }

    public static void markRemovalIfAbsent(Entity entity, Removal reason) {
        Run current = active(entity.level());
        if (current == null) {
            return;
        }
        Observation observation = current.observations.get(entity.getId());
        if (observation != null && observation.dimension.equals(entity.level().dimension())
                && observation.reason == null) {
            observation.reason = reason;
        }
    }

    public static void markCreateIntake(Entity entity, BlockPos collector, Removal stationaryReason) {
        Observation observation = markObservation(entity, stationaryReason);
        if (observation != null) {
            try {
                if (SableSubLevels.contains(entity.level(), collector)) {
                    observation.reason = Removal.CREATE_CONTRAPTION;
                }
            } catch (IllegalStateException ignored) {
                // Keep the known machine reason if Sable's plot lookup is unavailable.
            }
        }
    }

    /**
     * Classifies a {@code DISCARDED} removal that has no explicit marker yet, using the call stack.
     * This catches cleanup tools which discard an item directly.
     */
    public static void classifyDiscard(Entity entity) {
        Run current = active(entity.level());
        if (current == null) {
            return;
        }
        Observation observation = current.observations.get(entity.getId());
        if (observation == null || observation.reason != null) {
            return;
        }
        if (capturedByContraption()) {
            observation.reason = Removal.CREATE_STRUCTURE_CAPTURE;
            return;
        }
        Removal reason;
        if (entity instanceof ExperienceOrb) {
            reason = discardXpCaller();
        } else if (isPowerPoint(entity)) {
            reason = discardPowerPointCaller();
        } else if (entity instanceof Mob) {
            reason = discardMobCaller();
        } else if (entity instanceof ItemEntity item) {
            if (item.getAge() >= item.lifespan) {
                return;
            }
            reason = discardCaller();
        } else {
            reason = null;
        }
        if (reason != null) {
            observation.reason = reason;
        }
    }

    private static boolean isPowerPoint(Entity entity) {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()
                .equals("touhou_little_maid:power_point");
    }

    private static boolean capturedByContraption() {
        return DISCARD_WALKER.walk(frames -> {
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                if (frame.getClassName().equals("com.simibubi.create.content.contraptions.Contraption")
                        && frame.getMethodName().contains("removeBlocksFromWorld")) {
                    return true;
                }
            }
            return false;
        });
    }

    private static Removal discardXpCaller() {        return DISCARD_WALKER.walk(frames -> {
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                if (frame.getClassName().equals("net.minecraft.world.entity.ExperienceOrb")) {
                    return switch (frame.getMethodName()) {
                        case "playerTouch" -> Removal.XP_PICKUP;
                        case "merge", "tryMergeToExisting" -> Removal.XP_MERGED;
                        default -> null;
                    };
                }
            }
            return null;
        });
    }

    private static Removal discardPowerPointCaller() {
        return DISCARD_WALKER.walk(frames -> {
            Removal fallback = null;
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                String owner = frame.getClassName();
                String method = frame.getMethodName();
                if (owner.startsWith("net.minecraft.server.commands.")
                        || owner.startsWith("net.minecraft.commands.")
                        || owner.startsWith("neoforge_carpet.command.")) {
                    return Removal.COMMAND_CLEANUP;
                }
                if (!owner.equals("com.github.tartaricacid.touhoulittlemaid.entity.item.EntityPowerPoint")) {
                    continue;
                }
                switch (method) {
                    case "playerTouch" -> {
                        return Removal.POWER_POINT_PICKUP;
                    }
                    case "hurt" -> {
                        return Removal.POWER_POINT_DESTROYED;
                    }
                    case "take" -> fallback = Removal.POWER_POINT_ABSORBED;
                    case "tick" -> fallback = fallback == null ? Removal.POWER_POINT_EXPIRED : fallback;
                    default -> {
                    }
                }
            }
            return fallback;
        });
    }

    private static Removal discardMobCaller() {
        return DISCARD_WALKER.walk(frames -> {
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                String owner = frame.getClassName();
                String method = frame.getMethodName();
                if (owner.equals("net.minecraft.world.entity.Mob") && method.equals("checkDespawn")) {
                    return Removal.DESPAWN;
                }
                if (owner.startsWith("net.minecraft.world.entity.") && method.startsWith("convert")) {
                    return Removal.CONVERSION;
                }
                if (owner.equals("net.minecraft.world.entity.npc.Villager") && method.equals("thunderHit")) {
                    return Removal.STRUCK_BY_LIGHTNING;
                }
                if (owner.equals("net.minecraft.world.entity.animal.Pig") && method.equals("thunderHit")) {
                    return Removal.STRUCK_BY_LIGHTNING;
                }
                if (owner.equals("net.minecraft.world.entity.monster.Zombie") && method.equals("killedEntity")) {
                    return Removal.DEATH;
                }
                if (owner.equals("net.minecraft.world.entity.npc.Villager") && method.equals("convertTo")) {
                    return Removal.DEATH;
                }
            }
            return null;
        });
    }

    private static Removal discardCaller() {
        return DISCARD_WALKER.walk(frames -> {
            Iterator<StackFrame> iterator = frames.iterator();
            while (iterator.hasNext()) {
                StackFrame frame = iterator.next();
                String owner = frame.getClassName();
                if (owner.startsWith("net.minecraft.server.commands.")
                        || owner.startsWith("net.minecraft.commands.")) {
                    return Removal.COMMAND_CLEANUP;
                }
                if (owner.startsWith("com.cirserver.createciraddition.cleanup.")) {
                    return Removal.COMMAND_CLEANUP;
                }
                if (owner.startsWith("com.mrh0.createaddition.")) {
                    return owner.contains(".rolling_mill.")
                            ? Removal.CREATE_ADDITION_MILL : Removal.CREATE_ADDITION;
                }
                if (owner.startsWith("plus.dragons.createenchantmentindustry.")) {
                    if (owner.contains(".kinetics.fan.salvaging.")) {
                        return Removal.CEI_SALVAGING;
                    }
                    if (owner.contains(".kinetics.grindstone.")) {
                        return Removal.CEI_GRINDSTONE;
                    }
                    return Removal.CEI_OTHER;
                }
                if (owner.startsWith("appeng.")) {
                    if (owner.equals("appeng.items.tools.powered.MatterCannonItem")) {
                        return Removal.AE2_MATTER_CANNON;
                    }
                    return Removal.AE2_OTHER;
                }
                if (owner.startsWith("com.simibubi.create.")) {
                    // Specific Create mixins mark their own reasons before discard.
                    // This fallback covers machines that consume an item entity directly.
                    if (owner.contains(".kinetics.press.")) {
                        return Removal.CREATE_PRESS;
                    }
                    if (owner.contains(".kinetics.deployer.")) {
                        return Removal.CREATE_DEPLOYER;
                    }
                    if (owner.contains(".kinetics.millstone.")) {
                        return Removal.CREATE_MILLSTONE;
                    }
                    if (owner.contains(".kinetics.crafter.")) {
                        return Removal.CREATE_CRAFTER;
                    }
                    if (owner.contains(".processing.basin.")) {
                        return Removal.CREATE_BASIN;
                    }
                    return Removal.CREATE_MACHINE;
                }
            }
            return null;
        });
    }

    public static CrusherIntake markCrusherIntake(ItemEntity item) {
        Observation observation = markObservation(item, Removal.CREATE_CRUSHER);
        return observation == null ? null
                : new CrusherIntake(session.id, observation.dimension, observation.item, item.getId(), observation.started);
    }

    public static void markCrusherNoRecipe(CrusherIntake intake) {
        Run current = session;
        if (intake == null || current == null || !current.running || current.id != intake.sessionId
                || !current.server.isSameThread()) {
            return;
        }
        current.byDimension.get(intake.dimension).get(EntityType.ITEM).recordCrusherNoRecipe();
        if (intake.item != null) {
            current.itemsByDimension.get(intake.dimension).get(intake.item).recordCrusherNoRecipe();
        }
        if (current.recorder != null) {
            ServerLevel level = current.server.getLevel(intake.dimension);
            if (level != null) {
                long tick = level.getGameTime();
                current.trace("reclassify", tick, intake.dimension, EntityType.ITEM, intake.item, intake.entityId,
                        Removal.CREATE_CRUSHER_NO_RECIPE, Math.max(0, tick - intake.started));
            }
        }
    }

    public record CrusherIntake(long sessionId, ResourceKey<Level> dimension, Item item, int entityId, long started) {
    }

    private static Observation markObservation(Entity entity, Removal reason) {
        Run current = active(entity.level());
        if (current != null) {
            Observation observation = current.observations.get(entity.getId());
            if (observation != null && observation.dimension.equals(entity.level().dimension())) {
                observation.reason = reason;
                return observation;
            }
        }
        return null;
    }

    public static void structureChanged(Level level, boolean added) {
        Run current = active(level);
        if (current != null) {
            current.structures.computeIfAbsent(level.dimension(), unused -> new StructureChanges()).record(added);
        }
    }

    private static Removal defaultRemoval(Entity entity) {
        Entity.RemovalReason reason = entity.getRemovalReason();
        if (reason == null) {
            return Removal.UNLOADED;
        }
        if (reason == Entity.RemovalReason.UNLOADED_TO_CHUNK
                || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            return Removal.UNLOADED;
        }
        if (reason == Entity.RemovalReason.CHANGED_DIMENSION) {
            return Removal.DIMENSION_CHANGE;
        }
        if (entity instanceof LightningBolt) {
            return Removal.LIGHTNING_STRIKE_END;
        }
        if (isSuperGlue(entity)) {
            return Removal.CREATE_SUPER_GLUE;
        }
        if (isContraptionEntity(entity)) {
            return Removal.CREATE_CONTRAPTION_ENTITY;
        }
        return switch (reason) {
            case KILLED -> Removal.DEATH;
            case CHANGED_DIMENSION -> Removal.DIMENSION_CHANGE;
            case UNLOADED_TO_CHUNK, UNLOADED_WITH_PLAYER -> Removal.UNLOADED;
            case DISCARDED -> entity instanceof ItemEntity item && item.getAge() >= item.lifespan
                    ? Removal.ITEM_EXPIRED : Removal.DISCARDED;
        };
    }

    private static boolean isSuperGlue(Entity entity) {
        return entity.getClass().getName().equals(
                "com.simibubi.create.content.contraptions.glue.SuperGlueEntity");
    }

    private static boolean isContraptionEntity(Entity entity) {
        String type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        if (type.equals("create:contraption")
                || type.equals("create:stationary_contraption")
                || type.equals("create:gantry_contraption")
                || type.equals("create:carriage_contraption")) {
            return true;
        }
        Class<?> typeClass = entity.getClass();
        while (typeClass != null) {
            if (typeClass.getName().equals("com.simibubi.create.content.contraptions.AbstractContraptionEntity")) {
                return true;
            }
            typeClass = typeClass.getSuperclass();
        }
        return false;
    }

    private record SpawnHint(MobSpawnType type, SpawnSource source) {}

    static final class Run {
        final long id = ++nextSessionId;
        final MinecraftServer server;
        final LifetimeFilters filters;
        LifetimeRecorder recorder;
        Path recordingPath;
        final Map<ResourceKey<Level>, Map<EntityType<?>, Stats>> byDimension = new HashMap<>();
        final Map<ResourceKey<Level>, Map<Item, Stats>> itemsByDimension = new HashMap<>();
        final Map<ResourceKey<Level>, StructureChanges> structures = new HashMap<>();
        final Map<ResourceKey<Level>, StructureChanges> createStructures = new HashMap<>();
        final Map<ResourceKey<Level>, StructureChanges> createTrains = new HashMap<>();
        final Int2ObjectOpenHashMap<Observation> observations = new Int2ObjectOpenHashMap<>();
        // A spawn can be cancelled before the join event; the hint must not retain the entity.
        final Map<Entity, SpawnHint> spawnHints = new WeakHashMap<>();
        final long startTick;
        final long startNanos = System.nanoTime();
        long stoppedTicks;
        long stoppedNanos;
        long skipped;
        boolean running = true;

        private Run(MinecraftServer server, LifetimeFilters filters) {
            this.server = server;
            this.filters = filters;
            this.startTick = server.overworld().getGameTime();
        }

        void trace(String event, long tick, ResourceKey<Level> dimension, EntityType<?> type, Item item,
                   int entityId, Enum<?> reason, long age) {
            if (recorder == null) {
                return;
            }
            try {
                recorder.record(event, tick, dimension, type, item, entityId, reason, age);
            } catch (IOException error) {
                NeoForgeCarpet.LOGGER.warn("Could not write the lifetime recording {}", recordingPath, error);
                stopRecording();
            }
        }

        void stopRecording() {
            if (recorder == null) {
                return;
            }
            try {
                recorder.close();
            } catch (IOException error) {
                NeoForgeCarpet.LOGGER.warn("Could not close the lifetime recording {}", recordingPath, error);
            } finally {
                recorder = null;
            }
        }

        void stop() {
            stopRecording();
            stoppedTicks = elapsedTicks();
            stoppedNanos = elapsedNanos();
            running = false;
            observations.clear();
            observations.trim();
            spawnHints.clear();
        }

        long elapsedTicks() {
            return running ? Math.max(0, server.overworld().getGameTime() - startTick) : stoppedTicks;
        }

        long elapsedNanos() {
            return running ? Math.max(0, System.nanoTime() - startNanos) : stoppedNanos;
        }
    }

    static final class StructureChanges {
        long added;
        long removed;

        void record(boolean addition) {
            if (addition) {
                added++;
            } else {
                removed++;
            }
        }
    }

    static final class Stats {
        final EnumMap<MobSpawnType, Long> spawnTypes = new EnumMap<>(MobSpawnType.class);
        final EnumMap<SpawnSource, Long> sources = new EnumMap<>(SpawnSource.class);
        final EnumMap<Removal, Long> removals = new EnumMap<>(Removal.class);
        long started;
        long unspecifiedSpawns;
        long open;
        long ended;
        long lifetimeSamples;
        long minimumTicks = Long.MAX_VALUE;
        long maximumTicks;
        long totalTicks;


        void recordStart(MobSpawnType spawnType, SpawnSource source) {
            started++;
            open++;
            if (spawnType != null) {
                spawnTypes.merge(spawnType, 1L, Long::sum);
            } else if (source != null) {
                sources.merge(source, 1L, Long::sum);
            } else {
                unspecifiedSpawns++;
            }
        }

        void recordCrusherNoRecipe() {
            Long recorded = removals.get(Removal.CREATE_CRUSHER);
            if (recorded == null) {
                return;
            }
            if (recorded == 1L) {
                removals.remove(Removal.CREATE_CRUSHER);
            } else {
                removals.put(Removal.CREATE_CRUSHER, recorded - 1L);
            }
            removals.merge(Removal.CREATE_CRUSHER_NO_RECIPE, 1L, Long::sum);
        }

        void recordEnd(Removal reason, long ticks) {
            open--;
            ended++;
            removals.merge(reason, 1L, Long::sum);
            if (reason != Removal.UNLOADED) {
                lifetimeSamples++;
                minimumTicks = Math.min(minimumTicks, ticks);
                maximumTicks = Math.max(maximumTicks, ticks);
                totalTicks += ticks;
            }
        }
    }

    private static final class Observation {
        final ResourceKey<Level> dimension;
        final Stats stats;
        final Item item;
        final Stats itemStats;
        final long started;
        Removal reason;

        private Observation(ResourceKey<Level> dimension, Stats stats, Item item, Stats itemStats, long started) {
            this.dimension = dimension;
            this.stats = stats;
            this.item = item;
            this.itemStats = itemStats;
            this.started = started;
        }
    }
}
