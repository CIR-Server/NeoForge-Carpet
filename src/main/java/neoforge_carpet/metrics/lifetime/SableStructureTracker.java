package neoforge_carpet.metrics.lifetime;

import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2i;
import org.joml.Vector3dc;

final class SableStructureTracker {
    private static final String SABLE = "dev.ryanhcode.sable.";
    private static final Pattern REGION_NAME = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.slvlr");
    private static Access access;
    private static SavedAccess savedAccess;

    private SableStructureTracker() {
    }

    record Positions(List<StructureLocation> entries, boolean incomplete) {
    }

    static Positions locations(ServerLevel level) throws ReflectiveOperationException, IOException {
        Access api = access();
        Object container = api.container(level);
        BitSet slots = (BitSet) invoke(api.occupancy, container);
        int expected = slots.cardinality();
        var result = new HashMap<Integer, StructureLocation>();
        var origin = (Vector2i) invoke(api.origin, container);
        for (Object subLevel : api.loadedLevels(container)) {
            if ((boolean) api.isRemoved.invoke(subLevel)) {
                continue;
            }
            Object plot = api.plot.invoke(subLevel);
            var plotPos = (ChunkPos) api.plotPos.get(plot);
            int slot = (int) invoke(api.index, container, plotPos.x - origin.x, plotPos.z - origin.y);
            UUID id = (UUID) api.uuid.invoke(subLevel);
            String name = (String) api.name.invoke(subLevel);
            result.put(slot, api.location(id, name, api.pose.invoke(subLevel), true));
        }
        if (result.size() < expected) {
            addSaved(api, container, slots, expected, result);
        }
        return new Positions(List.copyOf(result.values()), result.size() < expected);
    }

    static boolean removeAt(ServerLevel level, BlockPos position) throws ReflectiveOperationException {
        Access api = access();
        Object container = api.container(level);
        Vec3 worldPoint = Vec3.atCenterOf(position);
        for (Object subLevel : api.loadedLevels(container)) {
            if ((boolean) api.isRemoved.invoke(subLevel)) {
                continue;
            }
            Vec3 local = (Vec3) api.inverse.invoke(api.pose.invoke(subLevel), worldPoint);
            BlockPos plotPos = BlockPos.containing(local);
            var chunkPos = new ChunkPos(plotPos);
            if (invoke(api.plotForChunk, container, chunkPos) != api.plot.invoke(subLevel)) {
                continue;
            }
            var chunk = (LevelChunk) invoke(api.chunk, container, chunkPos);
            if (chunk != null && !chunk.getBlockState(plotPos).isAir()) {
                invoke(api.remove, container, subLevel, api.removedReason);
                return true;
            }
        }
        return false;
    }

    private static Access access() throws ReflectiveOperationException {
        if (access == null) {
            access = new Access();
        }
        return access;
    }

    private static void addSaved(Access api, Object container, BitSet slots, int expected,
                                 Map<Integer, StructureLocation> result) throws ReflectiveOperationException, IOException {
        if (savedAccess == null) {
            savedAccess = new SavedAccess();
        }
        SavedAccess saved = savedAccess;
        Object holdingMap = invoke(saved.holdingMap, container);
        var held = (Map<?, ?>) saved.held.get(holdingMap);
        for (Object holding : held.values()) {
            addSavedPosition(api, saved, container, slots, result, saved.holdingData.invoke(holding));
        }
        if (result.size() >= expected) {
            return;
        }
        Object storage = saved.storage.invoke(holdingMap);
        Path directory = (Path) saved.folder.invoke(storage);
        int size = saved.regionSize.getInt(null);
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (var regions = Files.newDirectoryStream(directory, "r.*.slvlr")) {
            for (Path region : regions) {
                var name = REGION_NAME.matcher(region.getFileName().toString());
                if (!name.matches()) {
                    continue;
                }
                int startX = Integer.parseInt(name.group(1)) * size;
                int startZ = Integer.parseInt(name.group(2)) * size;
                for (int x = 0; x < size; x++) {
                    for (int z = 0; z < size; z++) {
                        var chunk = new ChunkPos(startX + x, startZ + z);
                        Object holding = saved.loadHolding.invoke(storage, chunk);
                        if (holding != null) {
                            for (Object pointer : (List<?>) saved.pointers.invoke(holding)) {
                                Object data = saved.loadLevel.invoke(storage, chunk, pointer);
                                addSavedPosition(api, saved, container, slots, result, data);
                            }
                        }
                        if (result.size() >= expected) {
                            return;
                        }
                    }
                }
            }
        }
    }

    private static void addSavedPosition(Access api, SavedAccess saved, Object container, BitSet slots,
                                         Map<Integer, StructureLocation> result, Object data)
            throws ReflectiveOperationException {
        if (data == null) {
            return;
        }
        var tag = (CompoundTag) saved.fullTag.invoke(data);
        var plot = tag.getCompound("plot");
        int slot = (int) invoke(api.index, container, plot.getInt("plot_x"), plot.getInt("plot_z"));
        if (slot >= 0 && slots.get(slot) && !result.containsKey(slot)) {
            UUID id = (UUID) saved.uuid.invoke(data);
            result.put(slot, api.location(id, tag.getString("display_name"), saved.pose.invoke(data), false));
        }
    }

    private static Object invoke(MethodHandle method, Object... arguments) throws ReflectiveOperationException {
        try {
            return method.invokeWithArguments(arguments);
        } catch (RuntimeException | Error ex) {
            throw ex;
        } catch (Throwable ex) {
            throw new ReflectiveOperationException(ex);
        }
    }

    private static final class Access {
        final MethodHandle getContainer, loadedLevels, origin, index, occupancy, plotForChunk, chunk, remove;
        final Method uuid, name, isRemoved, pose, position, inverse, plot;
        final Field plotPos;
        final Object removedReason;

        Access() throws ReflectiveOperationException {
            Class<?> container = Class.forName(SABLE + "api.sublevel.SubLevelContainer");
            Class<?> serverContainer = Class.forName(SABLE + "api.sublevel.ServerSubLevelContainer");
            Class<?> subLevel = Class.forName(SABLE + "sublevel.SubLevel");
            Class<?> levelPlot = Class.forName(SABLE + "sublevel.plot.LevelPlot");
            Class<?> poseType = Class.forName(SABLE + "companion.math.Pose3dc");
            Class<?> removalReason = Class.forName(SABLE + "sublevel.storage.SubLevelRemovalReason");
            // Resolve the server signatures directly; this class also declares a client-only overload.
            var lookup = MethodHandles.publicLookup();
            getContainer = lookup.findStatic(container, "getContainer", MethodType.methodType(serverContainer, ServerLevel.class));
            loadedLevels = lookup.findVirtual(container, "getAllSubLevels", MethodType.methodType(List.class));
            origin = lookup.findVirtual(container, "getOrigin", MethodType.methodType(Vector2i.class));
            index = lookup.findVirtual(container, "getIndex", MethodType.methodType(int.class, int.class, int.class));
            occupancy = lookup.findVirtual(container, "getOccupancy", MethodType.methodType(BitSet.class));
            uuid = subLevel.getMethod("getUniqueId");
            name = subLevel.getMethod("getName");
            isRemoved = subLevel.getMethod("isRemoved");
            pose = subLevel.getMethod("logicalPose");
            position = poseType.getMethod("position");
            inverse = poseType.getMethod("transformPositionInverse", Vec3.class);
            plot = subLevel.getMethod("getPlot");
            plotPos = levelPlot.getField("plotPos");
            plotForChunk = lookup.findVirtual(container, "getPlot", MethodType.methodType(levelPlot, ChunkPos.class));
            chunk = lookup.findVirtual(container, "getChunk", MethodType.methodType(LevelChunk.class, ChunkPos.class));
            remove = lookup.findVirtual(container, "removeSubLevel", MethodType.methodType(void.class, subLevel, removalReason));
            removedReason = removalReason.getField("REMOVED").get(null);
        }

        Object container(ServerLevel level) throws ReflectiveOperationException {
            Object container = invoke(getContainer, level);
            if (container == null) {
                throw new IllegalStateException("Sable has no container for this dimension");
            }
            return container;
        }

        List<?> loadedLevels(Object container) throws ReflectiveOperationException {
            return (List<?>) invoke(loadedLevels, container);
        }

        StructureLocation location(UUID id, String name, Object pose, boolean loaded) throws ReflectiveOperationException {
            var point = (Vector3dc) position.invoke(pose);
            return new StructureLocation(id, Component.literal(name == null || name.isBlank() ? id.toString() : name),
                    BlockPos.containing(point.x(), point.y(), point.z()), loaded);
        }
    }

    private static final class SavedAccess {
        final MethodHandle holdingMap;
        final Method storage, folder, loadHolding, pointers, loadLevel, holdingData, fullTag, uuid, pose;
        final Field held, regionSize;

        SavedAccess() throws ReflectiveOperationException {
            Class<?> container = Class.forName(SABLE + "api.sublevel.ServerSubLevelContainer");
            String prefix = SABLE + "sublevel.storage.";
            Class<?> map = Class.forName(prefix + "holding.SubLevelHoldingChunkMap");
            Class<?> chunk = Class.forName(prefix + "holding.SubLevelHoldingChunk");
            Class<?> pointer = Class.forName(prefix + "holding.SavedSubLevelPointer");
            Class<?> region = Class.forName(prefix + "region.SubLevelRegionFile");
            Class<?> saved = Class.forName(prefix + "serialization.SubLevelStorage");
            Class<?> data = Class.forName(prefix + "serialization.SubLevelData");
            Class<?> holding = Class.forName(prefix + "HoldingSubLevel");
            holdingMap = MethodHandles.publicLookup().findVirtual(container, "getHoldingChunkMap", MethodType.methodType(map));
            storage = map.getMethod("getStorage");
            held = map.getDeclaredField("allHoldingSubLevels");
            if (!held.trySetAccessible()) {
                throw new IllegalAccessException("Sable holding structures");
            }
            folder = saved.getMethod("getFolder");
            regionSize = region.getField("SIDE_LENGTH");
            loadHolding = saved.getMethod("attemptLoadHoldingChunk", ChunkPos.class);
            pointers = chunk.getMethod("getSubLevelPointers");
            loadLevel = saved.getMethod("attemptLoadSubLevel", ChunkPos.class, pointer);
            holdingData = holding.getMethod("data");
            fullTag = data.getMethod("fullTag");
            uuid = data.getMethod("uuid");
            pose = data.getMethod("pose");
        }
    }
}
