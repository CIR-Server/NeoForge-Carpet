package neoforge_carpet.compat;

import java.lang.reflect.Method;
import java.util.Locale;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

public record CirStorageSyncStats(long packets, long savedBytes, double averageMillis) {
    private static final CirStorageSyncStats UNAVAILABLE = new CirStorageSyncStats(-1, 0, 0);

    public static boolean available() {
        return ModList.get().isLoaded("create_cir_addition") && Access.INSTANCE != null;
    }

    public static CirStorageSyncStats read() {
        if (!available()) {
            return UNAVAILABLE;
        }
        var access = Access.INSTANCE;
        try {
            Object stats = access.instance().invoke(null);
            return new CirStorageSyncStats((long) access.packets().invoke(stats),
                    (long) access.saved().invoke(stats), (double) access.averageMillis().invoke(stats));
        } catch (ReflectiveOperationException ex) {
            return UNAVAILABLE;
        }
    }

    public Component format(CarpetLanguage language) {
        if (packets < 0) {
            return language.text("cir.storage_sync_unavailable");
        }
        return language.text("cir.storage_sync_summary", Long.toString(packets), formatBytes(savedBytes),
                String.format(Locale.ROOT, "%.3f", averageMillis)).withStyle(ChatFormatting.AQUA);
    }

    private static String formatBytes(long bytes) {
        if (bytes >= 1L << 30) {
            return String.format(Locale.ROOT, "%.2f GiB", bytes / (double) (1L << 30));
        }
        if (bytes >= 1L << 20) {
            return String.format(Locale.ROOT, "%.2f MiB", bytes / (double) (1L << 20));
        }
        if (bytes >= 1024) {
            return String.format(Locale.ROOT, "%.2f KiB", bytes / 1024.0);
        }
        return bytes + " B";
    }

    private record Access(Method instance, Method packets, Method saved, Method averageMillis) {
        private static final Access INSTANCE = load();

        private static Access load() {
            try {
                Class<?> type = Class.forName("com.cirserver.createciraddition.stats.CompressionStats");
                return new Access(type.getMethod("get"), type.getMethod("getTotalPackets"), type.getMethod("getTotalSaved"),
                        type.getMethod("getAverageCompressionTimeMs"));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Create CIR Addition's mounted storage compression statistics are unavailable", ex);
                return null;
            }
        }
    }
}
