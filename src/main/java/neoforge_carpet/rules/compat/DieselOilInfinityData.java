package neoforge_carpet.rules.compat;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** Persistent registry of oil chunks made infinite by the placement rule. */
public final class DieselOilInfinityData extends SavedData {
    private static final String DATA_NAME = "neoforge_carpet_diesel_oil_infinity";
    private final Map<Key, Integer> marked = new HashMap<>();

    public static DieselOilInfinityData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DieselOilInfinityData::new, DieselOilInfinityData::load, DataFixTypes.LEVEL),
                DATA_NAME);
    }

    public boolean contains(ResourceKey<Level> dimension, ChunkPos pos) {
        return marked.containsKey(new Key(dimension, pos.toLong()));
    }

    public void mark(ResourceKey<Level> dimension, ChunkPos pos, int originalAmount) {
        if (marked.putIfAbsent(new Key(dimension, pos.toLong()), originalAmount) == null) {
            setDirty();
        }
    }

    public Integer remove(ResourceKey<Level> dimension, ChunkPos pos) {
        Integer original = marked.remove(new Key(dimension, pos.toLong()));
        if (original != null) {
            setDirty();
        }
        return original;
    }

    public void clear() {
        if (!marked.isEmpty()) {
            marked.clear();
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<Key, Integer> entry : marked.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putString("dimension", entry.getKey().dimension().location().toString());
            item.putLong("chunk", entry.getKey().chunk());
            item.putInt("oil", entry.getValue());
            list.add(item);
        }
        tag.put("chunks", list);
        return tag;
    }

    private static DieselOilInfinityData load(CompoundTag tag, HolderLookup.Provider registries) {
        DieselOilInfinityData data = new DieselOilInfinityData();
        ListTag list = tag.getList("chunks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag item = list.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(item.getString("dimension"));
            if (id != null) {
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
                data.marked.put(new Key(dimension, item.getLong("chunk")), item.getInt("oil"));
            }
        }
        return data;
    }

    private record Key(ResourceKey<Level> dimension, long chunk) {
    }
}
