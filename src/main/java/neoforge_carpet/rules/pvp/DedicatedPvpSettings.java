package neoforge_carpet.rules.pvp;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import neoforge_carpet.mixin.rules.pvp.DedicatedServerSettingsAccess;
import neoforge_carpet.mixin.rules.pvp.DedicatedSettingsAccess;
import neoforge_carpet.mixin.rules.pvp.ServerPropertiesAccess;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import net.neoforged.neoforge.common.util.SortedProperties;

final class DedicatedPvpSettings {
    // Stored alongside pvp so a restart can restore a pre-existing enabled setting.
    private static final String RESTORE_PVP = "neoforge_carpet.restore-pvp";

    private DedicatedPvpSettings() {
    }

    static void apply(DedicatedServer server, boolean disabled) throws IOException {
        var settings = ((DedicatedServerSettingsAccess) server).neoforgeCarpet$settings();
        boolean changed = update(settings, disabled);
        if (disabled || changed) {
            server.setPvpAllowed(settings.getProperties().pvp);
        }
    }

    static boolean update(DedicatedServerSettings settings, boolean disabled) throws IOException {
        DedicatedServerProperties current = settings.getProperties();
        Properties properties = ((ServerPropertiesAccess) current).neoforgeCarpet$copyProperties();
        if (disabled && current.pvp) {
            properties.setProperty("pvp", "false");
            properties.setProperty(RESTORE_PVP, "true");
        } else if (!disabled && Boolean.parseBoolean(properties.getProperty(RESTORE_PVP))) {
            properties.setProperty("pvp", "true");
            properties.remove(RESTORE_PVP);
        } else {
            return false;
        }

        var access = (DedicatedSettingsAccess) settings;
        Path target = access.neoforgeCarpet$source().toAbsolutePath();
        if (Files.isSymbolicLink(target)) {
            target = target.toRealPath();
        }
        var updated = new DedicatedServerProperties(properties);
        writeProperties(target, properties);
        access.neoforgeCarpet$setProperties(updated);
        return true;
    }

    private static void writeProperties(Path target, Properties properties) throws IOException {
        Path temp = Files.createTempFile(target.getParent(), ".server-properties-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temp)) {
                SortedProperties.store(properties, writer, "Minecraft server properties");
            }
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
