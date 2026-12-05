package neoforge_carpet.rules.tnt;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.block.Block;

public final class TntExplosionSources {
    public static final TagKey<EntityType<?>> PRIMED_TNT = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("neoforge_carpet", "primed_tnt"));

    private static final TagKey<Block> TNT_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("neoforge_carpet", "tnt_blocks"));
    private static final ResourceLocation AE2LT_OVERLOAD_TNT =
            ResourceLocation.fromNamespaceAndPath("ae2lt", "overload_tnt");

    private TntExplosionSources() {
    }

    public static boolean isDelayedTnt(Entity source) {
        if (source == null || source instanceof MinecartTNT cart && !cart.isPrimed()) {
            return false;
        }
        return source.getType().is(PRIMED_TNT)
                || source instanceof PrimedTnt tnt && tnt.getBlockState().is(TNT_BLOCKS);
    }

    public static boolean supportsRayRules(Entity source) {
        return isDelayedTnt(source) && !AE2LT_OVERLOAD_TNT.equals(BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()));
    }
}
