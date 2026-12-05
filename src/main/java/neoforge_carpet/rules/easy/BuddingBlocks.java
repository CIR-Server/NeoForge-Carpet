package neoforge_carpet.rules.easy;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class BuddingBlocks {
    public static final TagKey<Block> BUDDING_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("neoforge_carpet", "budding_blocks"));

    private BuddingBlocks() {
    }
}
