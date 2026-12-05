package neoforge_carpet.metrics.lifetime;

import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.mixin.compat.CreateContraptionMotionAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.joml.Intersectiond;
import org.joml.Vector3d;

public final class CreateStructureTracker {
    private static final Map<ServerLevel, Map<UUID, StructureLocation>> UNLOADED = new WeakHashMap<>();
    private static final Vector3d GRID_X = new Vector3d(1, 0, 0);
    private static final Vector3d GRID_Y = new Vector3d(0, 1, 0);
    private static final Vector3d GRID_Z = new Vector3d(0, 0, 1);
    private static final Vector3d BLOCK_HALF_SIZE = new Vector3d(0.499999);

    private CreateStructureTracker() {
    }

    static void entityJoined(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !isOrdinaryContraption(entity)) {
            return;
        }
        var unloaded = UNLOADED.get(level);
        boolean reloaded = unloaded != null && unloaded.remove(entity.getUUID()) != null;
        if (!reloaded && !event.loadedFromDisk()) {
            recordContraptionChange(level, true);
        }
    }

    static void entityLeft(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !isOrdinaryContraption(entity)) {
            return;
        }
        var reason = entity.getRemovalReason();
        if (reason == Entity.RemovalReason.UNLOADED_TO_CHUNK || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            UNLOADED.computeIfAbsent(level, unused -> new HashMap<>()).put(entity.getUUID(), location(entity, false));
        } else if (reason != null && reason.shouldDestroy()) {
            recordContraptionChange(level, false);
        }
    }

    static void clear(MinecraftServer server) {
        UNLOADED.keySet().removeIf(level -> level.getServer() == server);
    }

    private static boolean isOrdinaryContraption(Entity entity) {
        Access api = Access.INSTANCE;
        return api != null && api.contraption.isInstance(entity) && !api.carriageEntity.isInstance(entity);
    }

    public static void trainChanged(Object manager, Object train, boolean added) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) {
            return;
        }
        var run = LifetimeTracker.forServer(server);
        Access api = Access.INSTANCE;
        if (run == null || !run.running || api == null) {
            return;
        }
        try {
            if (manager == api.railways.get(null)) {
                for (ResourceKey<Level> dimension : api.dimensions(train)) {
                    run.createTrains.computeIfAbsent(dimension, unused -> new LifetimeTracker.StructureChanges())
                            .record(added);
                }
            }
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Could not record a Create train change", ex);
        }
    }

    private static void recordContraptionChange(ServerLevel level, boolean added) {
        var run = LifetimeTracker.forServer(level.getServer());
        if (run != null && run.running) {
            run.createStructures.computeIfAbsent(level.dimension(), unused -> new LifetimeTracker.StructureChanges())
                    .record(added);
        }
    }

    record Population(int existing, int loaded) {
    }

    static Population contraptionPopulation(ServerLevel level) {
        int loaded = 0;
        for (Entity entity : level.getAllEntities()) {
            if (isOrdinaryContraption(entity) && !entity.isRemoved()) {
                loaded++;
            }
        }
        return new Population(loaded + UNLOADED.getOrDefault(level, Map.of()).size(), loaded);
    }

    static Population trainPopulation(ServerLevel level) {
        Access api = Access.INSTANCE;
        if (api == null) {
            return null;
        }
        int existing = 0;
        int loaded = 0;
        try {
            for (Object train : api.registry().values()) {
                TrainPresence presence = api.presence(level, train);
                if (presence == TrainPresence.LOADED) {
                    loaded++;
                }
                if (presence != TrainPresence.ABSENT) {
                    existing++;
                }
            }
            return new Population(existing, loaded);
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Could not read Create structure counts", ex);
            return null;
        }
    }

    static List<StructureLocation> locations(ServerLevel level) throws ReflectiveOperationException {
        Access api = Access.INSTANCE;
        if (api == null) {
            throw new IllegalStateException("Create's contraption API is unavailable");
        }
        var result = new ArrayList<>(UNLOADED.getOrDefault(level, Map.of()).values());
        for (Entity entity : level.getAllEntities()) {
            if (isOrdinaryContraption(entity) && !entity.isRemoved()) {
                result.add(location(entity, true));
            }
        }
        for (var entry : api.registry().entrySet()) {
            Object train = entry.getValue();
            Optional<BlockPos> position = api.position(level, train);
            if (position.isPresent()) {
                result.add(new StructureLocation(entry.getKey(), (Component) api.trainName.get(train),
                        position.get(), api.presence(level, train) == TrainPresence.LOADED));
            }
        }
        return result;
    }

    private static StructureLocation location(Entity entity, boolean loaded) {
        return new StructureLocation(entity.getUUID(), entity.getName(), entity.blockPosition(), loaded);
    }

    enum RemovalResult {
        REMOVED, NOT_FOUND, TRAIN
    }

    static RemovalResult removeAt(ServerLevel level, BlockPos position) throws ReflectiveOperationException {
        Access api = Access.INSTANCE;
        if (api == null) {
            throw new IllegalStateException("Create's contraption API is unavailable");
        }
        Entity target = null;
        Vec3 point = Vec3.atCenterOf(position);
        for (Entity entity : level.getAllEntities()) {
            if (!entity.isRemoved() && entity instanceof CreateContraptionMotionAccess motion
                    && api.hasBlock(entity, motion, point)) {
                if (api.carriageEntity.isInstance(entity)) {
                    return RemovalResult.TRAIN;
                }
                if (target == null) {
                    target = entity;
                }
            }
        }
        for (Object train : api.registry().values()) {
            if (api.position(level, train).filter(position::equals).isPresent()) {
                return RemovalResult.TRAIN;
            }
        }
        if (target == null) {
            return RemovalResult.NOT_FOUND;
        }
        target.ejectPassengers();
        target.discard();
        return RemovalResult.REMOVED;
    }

    private enum TrainPresence {
        ABSENT, STORED, LOADED
    }

    private record Access(Class<?> contraption, Class<?> carriageEntity, Field railways, Field trains,
                          Field trainName, Field carriages, Method presentDimensions, Method dimensionalCarriage,
                          Field carriageAnchor, Field liveCarriage, Method getContraption, Method getBlocks) {
        private static final Access INSTANCE = load();

        List<?> carriages(Object train) throws IllegalAccessException {
            return (List<?>) carriages.get(train);
        }

        @SuppressWarnings("unchecked")
        Map<UUID, ?> registry() throws IllegalAccessException {
            return (Map<UUID, ?>) trains.get(railways.get(null));
        }

        Optional<BlockPos> position(ServerLevel level, Object train) throws ReflectiveOperationException {
            for (Object carriage : carriages(train)) {
                Object dimensional = dimensionalCarriage.invoke(carriage, level.dimension());
                if (dimensional == null) {
                    continue;
                }
                if (carriageAnchor.get(dimensional) instanceof Vec3 anchor) {
                    return Optional.of(BlockPos.containing(anchor));
                }
                var reference = (Reference<?>) liveCarriage.get(dimensional);
                if (reference.get() instanceof Entity entity && !entity.isRemoved()
                        && level.getEntity(entity.getId()) == entity) {
                    return Optional.of(entity.blockPosition());
                }
            }
            return Optional.empty();
        }

        TrainPresence presence(ServerLevel level, Object train) throws ReflectiveOperationException {
            TrainPresence result = TrainPresence.ABSENT;
            for (Object carriage : carriages(train)) {
                Object dimensional = dimensionalCarriage.invoke(carriage, level.dimension());
                if (dimensional != null) {
                    result = TrainPresence.STORED;
                    var reference = (Reference<?>) liveCarriage.get(dimensional);
                    if (reference.get() instanceof Entity entity && !entity.isRemoved()
                            && level.getEntity(entity.getId()) == entity) {
                        return TrainPresence.LOADED;
                    }
                }
            }
            return result;
        }

        boolean hasBlock(Entity entity, CreateContraptionMotionAccess motion, Vec3 point) throws ReflectiveOperationException {
            Object structure = getContraption.invoke(entity);
            if (structure == null) {
                return false;
            }
            var blocks = (Map<?, ?>) getBlocks.invoke(structure);
            Vec3 center = motion.neoforgeCarpet$toLocal(point, 1);
            if (hasBlock(blocks, BlockPos.containing(center))) {
                return true;
            }
            // A moving or rotated block can occupy a world cell without covering its center.
            Vector3d x = vector(motion.neoforgeCarpet$toLocal(point.add(1, 0, 0), 1).subtract(center));
            Vector3d y = vector(motion.neoforgeCarpet$toLocal(point.add(0, 1, 0), 1).subtract(center));
            Vector3d z = vector(motion.neoforgeCarpet$toLocal(point.add(0, 0, 1), 1).subtract(center));
            Vector3d half = x.absolute(new Vector3d()).add(y.absolute(new Vector3d())).add(z.absolute(new Vector3d())).mul(0.5);
            BlockPos min = BlockPos.containing(center.x - half.x, center.y - half.y, center.z - half.z);
            BlockPos max = BlockPos.containing(center.x + half.x, center.y + half.y, center.z + half.z);
            Vector3d selection = vector(center);
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (hasBlock(blocks, pos) && Intersectiond.testObOb(selection, x, y, z, BLOCK_HALF_SIZE,
                        vector(Vec3.atCenterOf(pos)), GRID_X, GRID_Y, GRID_Z, BLOCK_HALF_SIZE)) {
                    return true;
                }
            }
            return false;
        }

        private static boolean hasBlock(Map<?, ?> blocks, BlockPos local) {
            return blocks.get(local) instanceof StructureBlockInfo block && !block.state().isAir();
        }

        private static Vector3d vector(Vec3 point) {
            return new Vector3d(point.x, point.y, point.z);
        }

        @SuppressWarnings("unchecked")
        List<ResourceKey<Level>> dimensions(Object train) throws ReflectiveOperationException {
            return (List<ResourceKey<Level>>) presentDimensions.invoke(train);
        }

        private static Access load() {
            if (!ModList.get().isLoaded("create")) {
                return null;
            }
            try {
                String trains = "com.simibubi.create.content.trains.";
                String contraptions = "com.simibubi.create.content.contraptions.";
                Class<?> manager = Class.forName(trains + "GlobalRailwayManager");
                Class<?> train = Class.forName(trains + "entity.Train");
                Class<?> carriage = Class.forName(trains + "entity.Carriage");
                Class<?> dimensional = Class.forName(trains + "entity.Carriage$DimensionalCarriageEntity");
                Class<?> entity = Class.forName(contraptions + "AbstractContraptionEntity");
                Class<?> structure = Class.forName(contraptions + "Contraption");
                return new Access(
                        entity,
                        Class.forName(trains + "entity.CarriageContraptionEntity"),
                        Class.forName("com.simibubi.create.Create").getField("RAILWAYS"),
                        manager.getField("trains"), train.getField("name"), train.getField("carriages"),
                        train.getMethod("getPresentDimensions"),
                        carriage.getMethod("getDimensionalIfPresent", ResourceKey.class),
                        dimensional.getField("positionAnchor"), dimensional.getField("entity"),
                        entity.getMethod("getContraption"), structure.getMethod("getBlocks"));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Create's structure counts are unavailable", ex);
                return null;
            }
        }
    }
}
