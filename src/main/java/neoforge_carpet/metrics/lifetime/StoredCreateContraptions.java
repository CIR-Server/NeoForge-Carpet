package neoforge_carpet.metrics.lifetime;

import java.io.DataInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.script.external.Vanilla;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;

final class StoredCreateContraptions {
    private static final Pattern REGION_NAME = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");
    private static final Set<String> CREATE_TYPES = Set.of(
            "create:contraption", "create:stationary_contraption", "create:gantry_contraption");

    private StoredCreateContraptions() {
    }

    record Saved(ChunkPos chunk, StructureLocation location) {
    }

    record Result(List<Saved> entries, boolean incomplete) {
    }

    static CompletableFuture<Result> scan(ServerLevel level) {
        Path directory = Vanilla.MinecraftServer_storageSource(level.getServer()).getDimensionPath(level.dimension())
                .resolve("entities");
        if (!Files.isDirectory(directory)) {
            return CompletableFuture.completedFuture(new Result(List.of(), false));
        }
        try {
            // Read through the world's existing I/O worker so pending entity saves take precedence.
            SimpleRegionStorage storage = StorageAccess.INSTANCE.storage(level);
            return CompletableFuture.supplyAsync(() -> scan(directory, storage), Util.nonCriticalIoPool());
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Could not access saved entity positions in {}", level.dimension().location(), ex);
            return CompletableFuture.completedFuture(new Result(List.of(), true));
        }
    }

    private static Result scan(Path directory, SimpleRegionStorage storage) {
        var found = new ArrayList<Saved>();
        boolean incomplete = false;
        try (var regions = Files.newDirectoryStream(directory, "r.*.mca")) {
            for (Path region : regions) {
                var name = REGION_NAME.matcher(region.getFileName().toString());
                if (!name.matches()) {
                    continue;
                }
                try {
                    int startX = Math.multiplyExact(Integer.parseInt(name.group(1)), 32);
                    int startZ = Math.multiplyExact(Integer.parseInt(name.group(2)), 32);
                    for (ChunkPos chunk : occupiedChunks(region, startX, startZ)) {
                        var data = storage.read(chunk).join();
                        if (data.isPresent()) {
                            for (Tag entry : data.get().getList("Entities", Tag.TAG_COMPOUND)) {
                                collect(found, chunk, (CompoundTag) entry);
                            }
                        }
                    }
                } catch (IOException | RuntimeException ex) {
                    incomplete = true;
                    NeoForgeCarpet.LOGGER.warn("Could not scan entity region {}", region, ex);
                }
            }
        } catch (IOException ex) {
            incomplete = true;
            NeoForgeCarpet.LOGGER.warn("Could not list saved entity regions in {}", directory, ex);
        }
        return new Result(found, incomplete);
    }

    private static List<ChunkPos> occupiedChunks(Path region, int startX, int startZ) throws IOException {
        var chunks = new ArrayList<ChunkPos>();
        try (var index = new DataInputStream(Files.newInputStream(region))) {
            for (int z = 0; z < 32; z++) {
                for (int x = 0; x < 32; x++) {
                    if (index.readInt() != 0) {
                        chunks.add(new ChunkPos(startX + x, startZ + z));
                    }
                }
            }
        }
        return chunks;
    }

    private static void collect(List<Saved> found, ChunkPos chunk, CompoundTag entity) {
        String type = entity.getString("id");
        if (CREATE_TYPES.contains(type) && entity.hasUUID("UUID")) {
            var pos = entity.getList("Pos", Tag.TAG_DOUBLE);
            if (pos.size() == 3) {
                found.add(new Saved(chunk, new StructureLocation(entity.getUUID("UUID"), Component.literal(type),
                        BlockPos.containing(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)), false)));
            }
        }
        for (Tag rider : entity.getList("Passengers", Tag.TAG_COMPOUND)) {
            collect(found, chunk, (CompoundTag) rider);
        }
    }

    private static final class StorageAccess {
        private static final StorageAccess INSTANCE = new StorageAccess();
        private Field manager;
        private Field permanentStorage;
        private Field regionStorage;

        SimpleRegionStorage storage(ServerLevel level) throws ReflectiveOperationException {
            if (regionStorage == null) {
                manager = openField(ServerLevel.class, "entityManager");
                permanentStorage = openField(PersistentEntitySectionManager.class, "permanentStorage");
                regionStorage = openField(EntityStorage.class, "simpleRegionStorage");
            }
            Object store = permanentStorage.get(manager.get(level));
            if (!(store instanceof EntityStorage)) {
                throw new IllegalStateException("The dimension uses a different entity storage implementation");
            }
            return (SimpleRegionStorage) regionStorage.get(store);
        }

        private static Field openField(Class<?> owner, String name) throws ReflectiveOperationException {
            Field field = owner.getDeclaredField(name);
            if (!field.trySetAccessible()) {
                throw new IllegalAccessException(owner.getName() + "." + name);
            }
            return field;
        }
    }
}
