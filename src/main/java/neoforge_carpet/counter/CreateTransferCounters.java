package neoforge_carpet.counter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

public final class CreateTransferCounters extends SavedData {
    private static final String FILE_ID = "neoforge_carpet_create_counters";
    private static final Factory<CreateTransferCounters> FACTORY = new Factory<>(CreateTransferCounters::new,
            (tag, registries) -> new CreateTransferCounters(tag), null);
    private static final Set<ResourceLocation> DEVICES = Set.of(create("brass_funnel"), create("brass_belt_funnel"),
            create("smart_chute"));
    private final Map<GlobalPos, HopperCounter> points = new LinkedHashMap<>();

    private CreateTransferCounters() {
    }

    private CreateTransferCounters(CompoundTag tag) {
        for (Tag entry : tag.getList("points", Tag.TAG_COMPOUND)) {
            CompoundTag point = (CompoundTag) entry;
            ResourceLocation dimension = ResourceLocation.tryParse(point.getString("dimension"));
            if (dimension != null && point.contains("pos", Tag.TAG_LONG)) {
                GlobalPos position = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension),
                        BlockPos.of(point.getLong("pos")));
                points.put(position, new HopperCounter(label(position)));
            }
        }
    }

    static CreateTransferCounters get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var saved = new ListTag();
        for (GlobalPos position : points.keySet()) {
            var point = new CompoundTag();
            point.putString("dimension", position.dimension().location().toString());
            point.putLong("pos", position.pos().asLong());
            saved.add(point);
        }
        tag.put("points", saved);
        return tag;
    }

    Map<GlobalPos, HopperCounter> points() {
        return points;
    }

    boolean addPoint(MinecraftServer server, GlobalPos position) {
        if (points.containsKey(position)) {
            return false;
        }
        var counter = new HopperCounter(label(position));
        counter.reset(server);
        points.put(position, counter);
        setDirty();
        return true;
    }

    boolean removePoint(GlobalPos position) {
        if (points.remove(position) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    static boolean supports(BlockState state) {
        return DEVICES.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    public static void record(Level level, BlockPos pos, Item item, int transferred) {
        record(level, pos, new ItemStack(item), transferred);
    }

    public static void record(Level level, BlockPos pos, ItemStack stack, int transferred) {
        if (transferred <= 0 || !CarpetSettings.createTransferCounters.value()
                || !(level instanceof ServerLevel serverLevel) || !serverLevel.getServer().isSameThread()) {
            return;
        }
        MinecraftServer server = serverLevel.getServer();
        HopperCounter counter = get(server).points.get(GlobalPos.of(serverLevel.dimension(), pos));
        if (counter != null && supports(serverLevel.getBlockState(pos))) {
            counter.add(server, stack, transferred);
        }
    }

    public static void recordOutput(Level level, BlockPos pos, Entity output, boolean spawned) {
        if (spawned && output instanceof ItemEntity item) {
            ItemStack stack = item.getItem();
            record(level, pos, stack, stack.getCount());
        }
    }

    static Component label(GlobalPos position) {
        return Component.literal(position.pos().toShortString());
    }

    private static ResourceLocation create(String id) {
        return ResourceLocation.fromNamespaceAndPath("create", id);
    }
}
