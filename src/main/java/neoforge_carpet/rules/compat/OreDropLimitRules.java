package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.Iterator;

/** Caps ore drops after the loot table has resolved, before item entities are spawned. */
public final class OreDropLimitRules {
    private static final int ORE_BLOCK_CAP = 1;
    private static final int RAW_ORE_CAP = 16;
    private static final int GEM_CAP = 8;

    private OreDropLimitRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, OreDropLimitRules::onDrops);
    }

    private static void onDrops(BlockDropsEvent event) {
        if (!CarpetSettings.oreDropLimit.value() || !event.getState().is(Tags.Blocks.ORES)) {
            return;
        }
        int oreBlocks = 0;
        int rawOres = 0;
        int gems = 0;
        Iterator<ItemEntity> iterator = event.getDrops().iterator();
        while (iterator.hasNext()) {
            ItemEntity entity = iterator.next();
            ItemStack stack = entity.getItem();
            int allowed;
            if (stack.is(Tags.Items.ORES)) {
                allowed = ORE_BLOCK_CAP - oreBlocks;
            } else if (stack.is(Tags.Items.RAW_MATERIALS)) {
                allowed = RAW_ORE_CAP - rawOres;
            } else if (stack.is(Tags.Items.GEMS)) {
                allowed = GEM_CAP - gems;
            } else {
                allowed = RAW_ORE_CAP - rawOres;
            }
            if (allowed <= 0) {
                iterator.remove();
                continue;
            }
            int kept = Math.min(stack.getCount(), allowed);
            if (stack.is(Tags.Items.ORES)) {
                oreBlocks += kept;
            } else if (stack.is(Tags.Items.RAW_MATERIALS)) {
                rawOres += kept;
            } else if (stack.is(Tags.Items.GEMS)) {
                gems += kept;
            } else {
                rawOres += kept;
            }
            if (kept < stack.getCount()) {
                stack.setCount(kept);
            }
        }
    }
}
