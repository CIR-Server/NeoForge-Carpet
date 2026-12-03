package neoforge_carpet.network;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side copy of the server's client-rules values.
 *
 * <p>Server rules live in the server config, which a remote client never sees. This cache is
 * filled by {@link ClientRulesPayload} on login and on every rule change, so client mixins can
 * follow the server value instead of their local default. Kept in common code and free of any
 * client-only class so it is safe to load on a dedicated server.</p>
 */
public final class ClientRuleCache {
    private static final Map<String, String> VALUES = new ConcurrentHashMap<>();

    private ClientRuleCache() {
    }

    public static void apply(Map<String, String> values) {
        VALUES.clear();
        VALUES.putAll(values);
    }

    public static void clear() {
        VALUES.clear();
    }

    public static String text(String name, String fallback) {
        return VALUES.getOrDefault(name, fallback);
    }

    public static boolean bool(String name, boolean fallback) {
        String value = VALUES.get(name);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    public static int integer(String name, int fallback) {
        String value = VALUES.get(name);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static float decimal(String name, float fallback) {
        String value = VALUES.get(name);
        if (value == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
