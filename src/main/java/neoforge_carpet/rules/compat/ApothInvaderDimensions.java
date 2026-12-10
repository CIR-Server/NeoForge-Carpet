package neoforge_carpet.rules.compat;

import neoforge_carpet.config.ApothInvaderDimensionConfig;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Dimension policy for Apotheosis invaders. */
public final class ApothInvaderDimensions {
    private ApothInvaderDimensions() {
    }

    public static boolean allowed(ResourceKey<Level> dimension) {
        ResourceLocation id = dimension.location();
        if (id.getNamespace().equals("minecraft")) {
            return true;
        }
        return switch (CarpetSettings.apothInvaderSpawnInModdedDimensions.value()) {
            case "false" -> false;
            case "true" -> configured(id);
            default -> true;
        };
    }

    private static boolean configured(ResourceLocation id) {
        try {
            var list = ApothInvaderDimensionConfig.DIMENSIONS.get();
            if (list == null) {
                return false;
            }
            String key = id.toString();
            for (String entry : list) {
                if (entry != null && entry.strip().equalsIgnoreCase(key)) {
                    return true;
                }
            }
        } catch (IllegalStateException ignored) {
            return false;
        }
        return false;
    }
}
