package neoforge_carpet.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.BitSet;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

public final class SableSubLevels {
    private record Access(Object helper, Method getContaining) {
    }

    private static final Access ACCESS = load();

    private SableSubLevels() {
    }

    public static boolean contains(Level level, BlockPos pos) {
        if (ACCESS == null) {
            return false;
        }
        try {
            return ACCESS.getContaining().invoke(ACCESS.helper(), level, pos) != null;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not check the Sable sub-level at " + pos, ex);
        }
    }

    public record Population(int existing, int loaded) {
    }

    public static Population population(ServerLevel level) {
        PopulationAccess api = PopulationAccess.INSTANCE;
        if (api == null) {
            return null;
        }
        try {
            Object container = api.getContainer.invoke(level);
            if (container == null) {
                return null;
            }
            // Sable reserves plot IDs for structures saved to disk, including ones that are unloaded.
            BitSet occupancy = (BitSet) api.getOccupancy.invoke(container);
            return new Population(occupancy.cardinality(), (int) api.getLoadedCount.invoke(container));
        } catch (Error error) {
            throw error;
        } catch (Throwable ex) {
            NeoForgeCarpet.LOGGER.warn("Could not read Sable's structure counts", ex);
            return null;
        }
    }

    private record PopulationAccess(MethodHandle getContainer, MethodHandle getOccupancy, MethodHandle getLoadedCount) {
        private static final PopulationAccess INSTANCE = load();

        private static PopulationAccess load() {
            if (!ModList.get().isLoaded("sable")) {
                return null;
            }
            try {
                Class<?> container = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                Class<?> serverContainer = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer");
                // Resolving the specific overload avoids loading Sable's client-only container on dedicated servers.
                var lookup = MethodHandles.publicLookup();
                return new PopulationAccess(
                        lookup.findStatic(container, "getContainer", MethodType.methodType(serverContainer, ServerLevel.class)),
                        lookup.findVirtual(container, "getOccupancy", MethodType.methodType(BitSet.class)),
                        lookup.findVirtual(container, "getLoadedCount", MethodType.methodType(int.class)));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Sable's structure counts are unavailable", ex);
                return null;
            }
        }
    }

    private static Access load() {
        if (!ModList.get().isLoaded("sable")) {
            return null;
        }
        try {
            Object helper = Class.forName("dev.ryanhcode.sable.Sable").getField("HELPER").get(null);
            return new Access(helper, helper.getClass().getMethod("getContaining", Level.class, Vec3i.class));
        } catch (ReflectiveOperationException | LinkageError ex) {
            NeoForgeCarpet.LOGGER.warn("Sable's sub-level lookup API is unavailable", ex);
            return null;
        }
    }
}
