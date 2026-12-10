package neoforge_carpet.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks each client's reported NeoForge Carpet version and installed mod ids. */
public final class ClientVersionTracker {
    public static final String MIN_CLIENT_VERSION = "1.1.0";
    private static final Map<UUID, ClientInfo> CLIENTS = new ConcurrentHashMap<>();

    private ClientVersionTracker() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ClientVersionTracker::onLogout);
    }

    public static void record(ServerPlayer player, String version, String mods) {
        if (version == null || version.isBlank()) {
            return;
        }
        Set<String> installed = Set.of();
        if (mods != null && !mods.isBlank()) {
            installed = Set.of(mods.split(","));
        }
        CLIENTS.put(player.getUUID(), new ClientInfo(version.strip(), installed));
    }

    public static boolean compatible(ServerPlayer player) {
        if (!player.connection.hasChannel(ClientVersionPayload.TYPE)) {
            return false;
        }
        ClientInfo info = CLIENTS.get(player.getUUID());
        return info != null && atLeast(info.version, MIN_CLIENT_VERSION);
    }

    public static boolean hasMod(ServerPlayer player, String modId) {
        if (!player.connection.hasChannel(ClientVersionPayload.TYPE)) {
            return false;
        }
        ClientInfo info = CLIENTS.get(player.getUUID());
        return info != null && info.mods.contains(modId);
    }

    /** Null when the client never sent the version payload (old client or no mod). */
    public static String version(ServerPlayer player) {
        if (!player.connection.hasChannel(ClientVersionPayload.TYPE)) {
            return null;
        }
        ClientInfo info = CLIENTS.get(player.getUUID());
        return info == null ? null : info.version;
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CLIENTS.remove(event.getEntity().getUUID());
    }

    static boolean atLeast(String version, String minimum) {
        int[] actual = numbers(version);
        int[] required = numbers(minimum);
        for (int i = 0; i < 3; i++) {
            if (actual[i] != required[i]) {
                return actual[i] > required[i];
            }
        }
        return true;
    }

    private static int[] numbers(String version) {
        String base = version == null ? "" : version.strip().split("-", 2)[0];
        base = base.replaceAll("[^0-9.].*$", "");
        String[] parts = base.split("\\.");
        int[] result = new int[3];
        for (int i = 0; i < 3 && i < parts.length; i++) {
            try {
                result[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException ignored) {
                result[i] = 0;
            }
        }
        return result;
    }

    private record ClientInfo(String version, Set<String> mods) {
    }
}
