package neoforge_carpet.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class CreateTrainPermissions {
    private CreateTrainPermissions() {
    }

    public static boolean allowsControl(Player player, Object vehicle, boolean notify) {
        if (unrestricted(player)) {
            return true;
        }
        Access api = Access.INSTANCE;
        if (api != null && !api.carriageEntity.isInstance(vehicle)) {
            return true;
        }
        try {
            if (api != null) {
                Object carriage = api.getCarriage.invoke(vehicle);
                Object train = carriage == null ? null : api.train.get(carriage);
                return allowsTrain(player, train, notify);
            }
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Could not determine the owner of a Create train", ex);
        }
        return denied(player, notify);
    }

    public static boolean allowsManualScheduleReturn(Player player, Object train) {
        if (unrestricted(player)) {
            return true;
        }
        var api = Access.INSTANCE;
        try {
            // The station returns a schedule to the player when disassembling a scheduled train.
            if (api != null && api.schedule.invoke(api.runtime.get(train)) == null) {
                return true;
            }
        } catch (ReflectiveOperationException ex) {
            NeoForgeCarpet.LOGGER.warn("Could not determine whether a Create train has a schedule", ex);
        }
        return allowsTrain(player, train, true);
    }

    private static boolean allowsTrain(Player player, Object train, boolean notify) {
        if (train == null || unrestricted(player)) {
            return true;
        }
        if (CarpetSettings.createTrainControlPermission.value().equals("owner") && Access.INSTANCE != null) {
            try {
                if (player.getUUID().equals(Access.INSTANCE.owner.get(train))) {
                    return true;
                }
            } catch (IllegalAccessException ex) {
                NeoForgeCarpet.LOGGER.warn("Could not determine the owner of a Create train", ex);
            }
        }
        return denied(player, notify);
    }

    private static boolean unrestricted(Player player) {
        return CarpetSettings.createTrainControlPermission.value().equals("true") || player == null
                || player.level().isClientSide() || player.hasPermissions(2);
    }

    private static boolean denied(Player player, boolean notify) {
        if (notify && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(CarpetLanguage.forPlayer(serverPlayer).text("create.train_permission_denied"), true);
        }
        return false;
    }

    private record Access(Class<?> carriageEntity, Method getCarriage, Field train, Field owner, Field runtime, Method schedule) {
        private static final Access INSTANCE = load();

        private static Access load() {
            try {
                String prefix = "com.simibubi.create.content.trains.entity.";
                Class<?> entity = Class.forName(prefix + "CarriageContraptionEntity");
                Class<?> carriage = Class.forName(prefix + "Carriage");
                Class<?> train = Class.forName(prefix + "Train");
                Field runtime = train.getField("runtime");
                return new Access(entity, entity.getMethod("getCarriage"), carriage.getField("train"),
                        train.getField("owner"), runtime, runtime.getType().getMethod("getSchedule"));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Create's train ownership API is unavailable", ex);
                return null;
            }
        }
    }
}
