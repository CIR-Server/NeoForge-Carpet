package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class SablePlayerTracking {
    private static final SablePlayerTracking ACCESS = load();
    private final Method getTracking;
    private final Method setTracking;
    private final Method getCollision;
    private final Field collisionTracking;

    public static boolean onStructure(ServerPlayer player) {
        if (ACCESS == null) return false;
        try {
            if (ACCESS.getTracking.invoke(player) != null) return true;
            var vehicle = player.getRootVehicle();
            return vehicle != player && ACCESS.getTracking.invoke(vehicle) != null;
        } catch (ReflectiveOperationException | IllegalArgumentException ex) {
            return false;
        }
    }

    static Object suspend(CarpetPlayer player) {
        return ACCESS == null || player.isPassenger() ? null : ACCESS.suspendTracking(player);
    }

    static void resume(CarpetPlayer player, Object tracking) {
        if (tracking != null) {
            ACCESS.set(player, tracking);
        }
    }

    static void update(CarpetPlayer player) {
        if (ACCESS != null && !player.isPassenger()) {
            ACCESS.clearIfDetached(player);
        }
    }

    private Object suspendTracking(CarpetPlayer player) {
        try {
            Object tracking = getTracking.invoke(player);
            if (tracking != null) {
                set(player, null);
            }
            return tracking;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Sable player tracking check failed", ex);
        }
    }

    private void clearIfDetached(CarpetPlayer player) {
        try {
            if (getTracking.invoke(player) != null) {
                Object collision = getCollision.invoke(player);
                if (collision != null && collisionTracking.get(collision) == null) {
                    set(player, null);
                }
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Sable player collision check failed", ex);
        }
    }

    private void set(CarpetPlayer player, Object tracking) {
        try {
            setTracking.invoke(player, tracking);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Sable player tracking update failed", ex);
        }
    }

    private static SablePlayerTracking load() {
        if (!ModList.get().isLoaded("sable")) {
            return null;
        }
        try {
            var extension = Class.forName("dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension");
            return new SablePlayerTracking(extension);
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Sable player tracking API is unavailable", ex);
            return null;
        }
    }

    private SablePlayerTracking(Class<?> extension) throws ReflectiveOperationException {
        getTracking = extension.getMethod("sable$getTrackingSubLevel");
        setTracking = extension.getMethod("sable$setTrackingSubLevel", getTracking.getReturnType());
        getCollision = extension.getMethod("sable$getCollisionInfo");
        collisionTracking = getCollision.getReturnType().getField("trackingSubLevel");
    }
}
