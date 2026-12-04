package neoforge_carpet.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class CreateVaultPistonMovement {
    private static final Access ACCESS = Access.load();

    private CreateVaultPistonMovement() {
    }

    public static boolean available() {
        return ACCESS != null;
    }

    public static void splitAfterRemoval(BlockEntity part, CompoundTag carriedData) {
        try {
            // Create's normal removal also splits the structure after the removed part is detached.
            ACCESS.splitMulti().invokeExact(part);
        } catch (Error error) {
            throw error;
        } catch (Throwable ex) {
            throw new IllegalStateException("Could not split the Create item vault at " + part.getBlockPos(), ex);
        }

        // Each part owns its inventory. Only the topology is rebuilt at the destination.
        carriedData.remove("Controller");
        carriedData.remove("LastKnownPos");
        carriedData.putInt("Size", 1);
        carriedData.putInt("Length", 1);
        carriedData.putBoolean("Uninitialized", true);
    }

    public static BlockState singlePartState(BlockState state) {
        return ACCESS == null ? state : state.setValue(ACCESS.large(), false);
    }

    public static IItemHandler inventoryOfPart(BlockEntity part) {
        if (ACCESS == null) {
            return null;
        }
        try {
            return (IItemHandler) ACCESS.inventory().invokeExact(part);
        } catch (Error error) {
            throw error;
        } catch (Throwable ex) {
            throw new IllegalStateException("Could not recover the Create item vault inventory at " + part.getBlockPos(), ex);
        }
    }

    private record Access(MethodHandle splitMulti, MethodHandle inventory, BooleanProperty large) {
        private static Access load() {
            try {
                Class<?> block = Class.forName("com.simibubi.create.content.logistics.vault.ItemVaultBlock");
                Class<?> blockEntity = Class.forName("com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity");
                Class<?> connectivity = Class.forName("com.simibubi.create.api.connectivity.ConnectivityHandler");
                var lookup = MethodHandles.publicLookup();
                return new Access(
                        lookup.findStatic(connectivity, "splitMulti", MethodType.methodType(void.class, BlockEntity.class)),
                        lookup.findVirtual(blockEntity, "getInventoryOfBlock", MethodType.methodType(ItemStackHandler.class))
                                .asType(MethodType.methodType(IItemHandler.class, BlockEntity.class)),
                        (BooleanProperty) block.getField("LARGE").get(null));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Create item vault piston movement is unavailable", ex);
                return null;
            }
        }
    }
}
