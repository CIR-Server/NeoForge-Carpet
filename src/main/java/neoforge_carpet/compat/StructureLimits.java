package neoforge_carpet.compat;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class StructureLimits {
    private StructureLimits() {}

    public static int limit(String value) {
        if (value.equals("false")) return 0;
        try {
            return Math.max(0, Integer.parseInt(value));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public static float cap(float speed, Level level, boolean angular) {
        var rule = CarpetSettings.createContraptionSpeedLimit;
        int rpm = level != null && level.isClientSide
                ? limit(ClientRuleCache.text(rule.name, "false")) : limit(rule.value());
        if (rpm <= 0) return speed;
        // Create converts RPM to degrees/tick or blocks/tick. Keep the sign and smaller end-of-stroke steps.
        float max = angular ? rpm * 0.3F : rpm / 512.0F;
        return Math.copySign(Math.min(Math.abs(speed), max), speed);
    }

    public static boolean inRange(double dx, double dy, double dz, int max) {
        return dx * dx + dz * dz <= (double) max * max + 1e-6 && Math.abs(dy) <= max + 1e-6;
    }

    public static double approach(double speed, double distance) {
        return Math.copySign(Math.min(Math.abs(speed), Math.max(0, distance - 0.5)), speed);
    }

    public static Component check(ServerLevel level, int blocks, int additions, CarpetLanguage lang) {
        int size = limit(CarpetSettings.sableAssemblyBlockLimit.value());
        if (size > 0 && blocks > size) return lang.text("rules.assembly_over_size", size);
        int max = limit(CarpetSettings.sableMaxActiveStructures.value());
        if (max > 0 && (long) SableAccess.loaded(level) + additions > max) {
            return lang.text("rules.assembly_over_count", max);
        }
        return null;
    }
}
