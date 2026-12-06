package neoforge_carpet.compat;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/**
 * WorldEdit's navigation wand checks worldedit.navigation.* permissions in
 * canUse() before it changes anything. Denying those permissions is a real
 * feature switch: no teleport action runs, while ordinary compass interactions
 * (lodestone, block use) continue through vanilla handlers untouched.
 */
public final class WorldEditRules {
    private static boolean installed;

    private WorldEditRules() {
    }

    public static void install() {
        if (installed || !ModList.get().isLoaded("worldedit")) {
            return;
        }
        try {
            Class<?> worldEditClass = Class.forName("com.sk89q.worldedit.neoforge.NeoForgeWorldEdit");
            Object worldEdit = worldEditClass.getField("inst").get(null);
            if (worldEdit == null) {
                return;
            }
            Class<?> providerType = Class.forName("com.sk89q.worldedit.neoforge.NeoForgePermissionsProvider");
            Object original = worldEditClass.getMethod("getPermissionsProvider").invoke(worldEdit);
            Object proxy = Proxy.newProxyInstance(
                    providerType.getClassLoader(),
                    new Class<?>[]{providerType},
                    (proxyObject, method, args) -> {
                        if (method.getName().equals("hasPermission") && args != null && args.length == 2
                                && args[0] instanceof ServerPlayer player
                                && args[1] instanceof String permission
                                && permission.startsWith("worldedit.navigation.")
                                && !player.isCreative()
                                && !CarpetSettings.allowCompassTp.value()) {
                            return false;
                        }
                        try {
                            return method.invoke(original, args);
                        } catch (InvocationTargetException ex) {
                            throw ex.getCause();
                        }
                    });
            worldEditClass.getMethod("setPermissionsProvider", providerType).invoke(worldEdit, proxy);
            installed = true;
        } catch (ReflectiveOperationException | LinkageError ex) {
            NeoForgeCarpet.LOGGER.warn("Could not install the WorldEdit navigation permission gate", ex);
        }
    }
}
