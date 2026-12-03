package neoforge_carpet.metrics.lifetime;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

final class LifetimeRecorder implements AutoCloseable {
    final Path path;
    private final BufferedWriter writer;

    private LifetimeRecorder(Path path, BufferedWriter writer) {
        this.path = path;
        this.writer = writer;
    }

    static LifetimeRecorder open(MinecraftServer server) throws IOException {
        Path directory = server.getWorldPath(LevelResource.ROOT).resolve("neoforge_carpet").resolve("lifetime");
        Files.createDirectories(directory);
        Path path = Files.createTempFile(directory, "lifetime-", ".csv");
        BufferedWriter writer = Files.newBufferedWriter(path);
        try {
            writer.write("event,tick,dimension,entity_type,item,entity_id,reason,age_ticks");
            writer.newLine();
            writer.flush();
            return new LifetimeRecorder(path, writer);
        } catch (IOException error) {
            try {
                writer.close();
            } catch (IOException closeError) {
                error.addSuppressed(closeError);
            }
            throw error;
        }
    }

    void record(String event, long tick, ResourceKey<Level> dimension, EntityType<?> type, Item item,
                int entityId, Enum<?> reason, long age) throws IOException {
        writer.write(event + "," + tick + "," + dimension.location() + "," + BuiltInRegistries.ENTITY_TYPE.getKey(type)
                + "," + (item == null ? "" : BuiltInRegistries.ITEM.getKey(item)) + "," + entityId + ","
                + (reason == null ? "unspecified" : reason.name().toLowerCase(Locale.ROOT)) + "," + age);
        writer.newLine();
    }

    @Override
    public void close() throws IOException {
        writer.close();
    }
}
