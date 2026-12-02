// New in the NeoForge port (no upstream equivalent): registry-name budding matcher used by the
// movableAmethyst rule. Ported Carpet code it complements: BlockBehaviourBlockStateBase_mixin.
package neoforge_carpet.rules.easy;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BuddingAmethystBlock;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Registry-name detection of "budding" blocks for the {@code movableAmethyst} rule.
 *
 * <p>Upstream only accepted {@link BuddingAmethystBlock}, which misses modded budding blocks
 * (AE2's flawless/flawed/chipped/damaged budding certus quartz, ExtendedAE's entro budding,
 * AE2LT's overload budding, applied generators' budding ember, NeoEcoAE's energized crystal and
 * the extendedae_plus lattra family in the pack). Matching is done on the registry path segment,
 * never on translation names, with the documented pattern
 * {@code (?:^|[/_])budding(?:$|[/_])}: it accepts {@code minecraft:budding_amethyst},
 * {@code ae2:flawless_budding_quartz}, {@code extendedae:entro_budding_fully} but not unrelated
 * names such as {@code foo:notbudding}. Vanilla budding amethyst is additionally matched by type
 * so the rule keeps working if a pack re-registers it under an unexpected name.</p>
 *
 * <p>Blocks are snapshotted after the registries freeze (see
 * {@link EasyRules#applyStartup}) and looked up through a plain set afterwards; the lazy
 * fallback covers any call that happens before the snapshot and any late registration.</p>
 */
public final class BuddingBlocks {
    /** Path-segment match: start or {@code _}/{@code /} before, and end or {@code _}/{@code /} after. */
    private static final Pattern BUDDING_PATH = Pattern.compile("(?:^|[/_])budding(?:$|[/_])");

    private static volatile Set<Block> buddingBlocks;

    private BuddingBlocks() {
    }

    public static boolean isBudding(Block block) {
        if (block instanceof BuddingAmethystBlock) {
            return true;
        }
        Set<Block> cached = buddingBlocks;
        if (cached == null) {
            cached = refresh();
        }
        if (cached.contains(block)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        return id != null && BUDDING_PATH.matcher(id.getPath()).find();
    }

    /** Rebuilds the snapshot from the block registry and returns it. */
    public static Set<Block> refresh() {
        Set<Block> blocks = new HashSet<>();
        for (Map.Entry<ResourceKey<Block>, Block> entry : BuiltInRegistries.BLOCK.entrySet()) {
            if (BUDDING_PATH.matcher(entry.getKey().location().getPath()).find()) {
                blocks.add(entry.getValue());
            }
        }
        buddingBlocks = blocks;
        return blocks;
    }

    public static void clear() {
        buddingBlocks = null;
    }
}
