package neoforge_carpet.rules.tnt;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.MinecartTNT;

public final class TntExplosionSources {
    private static final ResourceLocation AE2LT_OVERLOAD_TNT =
            ResourceLocation.fromNamespaceAndPath("ae2lt", "overload_tnt");

    private TntExplosionSources() {
    }

    public static boolean isDelayedTnt(Entity source) {
        return delayedTntId(source) != null;
    }

    public static boolean supportsRayRules(Entity source) {
        ResourceLocation id = delayedTntId(source);
        return id != null && !id.equals(AE2LT_OVERLOAD_TNT);
    }

    private static ResourceLocation delayedTntId(Entity source) {
        if (!(source instanceof PrimedTnt) && !(source instanceof MinecartTNT cart && cart.isPrimed())) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(source.getType());
        return id != null && id.getPath().contains("tnt") ? id : null;
    }
}
