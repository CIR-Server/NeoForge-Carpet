// Movement exclusions and carried-block data adapted from Fabric Carpet and Carpet: NeoForged (MIT).
package neoforge_carpet.rules.piston;

import java.util.function.BooleanSupplier;
import neoforge_carpet.compat.CreateVaultPistonMovement;
import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

public final class PistonBlockEntities {
    // Compatible with the in-flight NBT in Fabric Carpet and Carpet: NeoForged.
    public static final String CARRIED_DATA = "carriedTileEntityCM";

    private static final ResourceLocation ITEM_VAULT = ResourceLocation.parse("create:item_vault");
    private static final ThreadLocal<Restoration> RESTORATION = new ThreadLocal<>();
    private static final ThreadLocal<Capture> CAPTURE = new ThreadLocal<>();
    private static final boolean SUPPLEMENTARIES = ModList.get().isLoaded("supplementaries");

    private PistonBlockEntities() {
    }

    public interface Carrier {
        CompoundTag carpet$getCarriedData();

        void carpet$setCarriedData(CompoundTag data);
    }

    public static boolean allowsMovement(Level level, BlockPos pos, Direction movement, BlockState state) {
        if (level.isClientSide) {
            return false;
        }
        Block block = state.getBlock();
        if (block instanceof ShulkerBoxBlock) {
            return CarpetSettings.movableShulkerBox.value() && outsidePhysicalStructures(level, pos, movement);
        }
        return CarpetSettings.movableBlockEntities.value() && supportsBlock(block)
                && outsidePhysicalStructures(level, pos, movement);
    }

    public static PushReaction pushReaction(Level level, BlockPos pos, Direction movement,
                                            BlockState state, PushReaction original) {
        if (original == PushReaction.DESTROY && state.getBlock() instanceof ShulkerBoxBlock
                && allowsMovement(level, pos, movement, state)) {
            return PushReaction.NORMAL;
        }
        return original;
    }

    private static boolean outsidePhysicalStructures(Level level, BlockPos pos, Direction movement) {
        return !SableSubLevels.contains(level, pos) && !SableSubLevels.contains(level, pos.relative(movement));
    }

    private static boolean supportsBlock(Block block) {
        if (block instanceof ChestBlock || block instanceof BarrelBlock) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        return switch (id.getNamespace()) {
            case "minecraft" -> block != Blocks.ENDER_CHEST && block != Blocks.ENCHANTING_TABLE
                    && block != Blocks.END_GATEWAY && block != Blocks.END_PORTAL
                    && block != Blocks.MOVING_PISTON && block != Blocks.SPAWNER;
            case "create" -> id.equals(ITEM_VAULT) && CreateVaultPistonMovement.available();
            case "ae2" -> isSkyChest(id);
            case "supplementaries" -> id.getPath().equals("pedestal") || id.getPath().equals("item_shelf")
                    || hasPackedSupplementariesDrop(id);
            case "twilightforest" -> id.getPath().equals("skull_chest");
            default -> false;
        };
    }

    private static boolean isSkyChest(ResourceLocation id) {
        return id.getNamespace().equals("ae2")
                && (id.getPath().equals("sky_stone_chest") || id.getPath().equals("smooth_sky_stone_chest"));
    }

    private static boolean hasPackedSupplementariesDrop(ResourceLocation id) {
        if (!id.getNamespace().equals("supplementaries")) {
            return false;
        }
        String path = id.getPath();
        return path.equals("lunch_basket") || path.equals("present") || path.startsWith("present_")
                || path.equals("trapped_present") || path.startsWith("trapped_present_");
    }

    public static CompoundTag detach(Level level, BlockEntity entity, BlockState state) {
        CompoundTag carried = entity.saveWithoutMetadata(level.registryAccess());
        level.removeBlockEntity(entity.getBlockPos());
        if (ITEM_VAULT.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))) {
            CreateVaultPistonMovement.splitAfterRemoval(entity, carried);
        }
        if (SUPPLEMENTARIES) {
            CAPTURE.set(new Capture(level, entity.getBlockPos()));
        }
        return carried;
    }

    public static boolean duringMove(BooleanSupplier move) {
        if (!SUPPLEMENTARIES) {
            return move.getAsBoolean();
        }
        Capture previous = CAPTURE.get();
        CAPTURE.remove();
        try {
            return move.getAsBoolean();
        } finally {
            if (previous == null) {
                CAPTURE.remove();
            } else {
                CAPTURE.set(previous);
            }
        }
    }

    public static boolean alreadyCaptured(Level level, BlockPos source) {
        Capture capture = CAPTURE.get();
        return capture != null && capture.level() == level && capture.source().equals(source);
    }

    public static BlockState placementState(BlockState state) {
        return ITEM_VAULT.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))
                ? CreateVaultPistonMovement.singlePartState(state) : state;
    }

    public static boolean restore(Level level, BlockPos pos, BlockState state, CompoundTag data,
                                  BooleanSupplier place) {
        Restoration previous = RESTORATION.get();
        RESTORATION.set(new Restoration(level, pos, state, data));
        try {
            return place.getAsBoolean();
        } finally {
            if (previous == null) {
                RESTORATION.remove();
            } else {
                RESTORATION.set(previous);
            }
        }
    }

    // Initialize the native destination block entity before registration, capability exposure or neighbor updates.
    public static BlockEntity initialize(Level level, BlockPos pos, BlockState state, BlockEntity entity) {
        Restoration restoration = RESTORATION.get();
        if (restoration != null && !restoration.loaded && entity != null
                && restoration.level == level && restoration.pos.equals(pos) && restoration.state == state) {
            restoration.loaded = true;
            entity.setLevel(level);
            entity.loadWithComponents(restoration.data, level.registryAccess());
        }
        return entity;
    }

    public static BlockEntity forLoot(ServerLevel level, PistonMovingBlockEntity mover, CompoundTag data) {
        if (!(mover.getMovedState().getBlock() instanceof EntityBlock factory)) {
            return null;
        }
        BlockEntity entity = factory.newBlockEntity(mover.getBlockPos(), mover.getMovedState());
        if (entity != null) {
            entity.setLevel(level);
            entity.loadWithComponents(data, level.registryAccess());
        }
        return entity;
    }

    public static void dropContents(ServerLevel level, PistonMovingBlockEntity mover, CompoundTag data) {
        BlockEntity entity = forLoot(level, mover, data);
        BlockPos pos = mover.getBlockPos();
        BlockState state = mover.getMovedState();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (ITEM_VAULT.equals(id) && entity != null) {
            spill(level, pos, CreateVaultPistonMovement.inventoryOfPart(entity));
        } else if (isSkyChest(id) && entity != null) {
            spill(level, pos, level.getCapability(Capabilities.ItemHandler.BLOCK, pos, state, entity, null));
        } else if (entity instanceof Container container && !(entity instanceof ShulkerBoxBlockEntity)
                && !hasPackedSupplementariesDrop(id)) {
            Containers.dropContents(level, pos, container);
        } else if (entity instanceof CampfireBlockEntity campfire) {
            Containers.dropContents(level, pos, campfire.getItems());
        } else if (entity instanceof LecternBlockEntity lectern) {
            Block.popResource(level, pos, lectern.getBook());
        }
    }

    private static void spill(ServerLevel level, BlockPos pos, IItemHandler inventory) {
        if (inventory == null) {
            return;
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(slot).copy());
        }
    }

    private record Capture(Level level, BlockPos source) {
    }

    private static final class Restoration {
        private final Level level;
        private final BlockPos pos;
        private final BlockState state;
        private final CompoundTag data;
        private boolean loaded;

        private Restoration(Level level, BlockPos pos, BlockState state, CompoundTag data) {
            this.level = level;
            this.pos = pos;
            this.state = state;
            this.data = data;
        }
    }
}
