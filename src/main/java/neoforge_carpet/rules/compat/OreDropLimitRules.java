package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.Iterator;

/** Limit bonus ore blocks after loot and enchantment modifiers have run. */
public final class OreDropLimitRules {
    private OreDropLimitRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, OreDropLimitRules::onDrops);
    }

    private static void onDrops(BlockDropsEvent event) {
        if (!CarpetSettings.oreDropLimit.value() || !(event.getBreaker() instanceof Player)
                || !event.getState().is(Tags.Blocks.ORES) || event.getTool().isEmpty()) {
            return;
        }
        var silkTouch = event.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH);
        if (event.getTool().getEnchantmentLevel(silkTouch) <= 0) {
            return;
        }
        Item original = event.getState().getBlock().asItem();
        boolean keptOriginal = false;
        Iterator<ItemEntity> iterator = event.getDrops().iterator();
        while (iterator.hasNext()) {
            ItemStack stack = iterator.next().getItem();
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(original) && !keptOriginal) {
                stack.setCount(1);
                keptOriginal = true;
            } else if (stack.is(original) || stack.is(Tags.Items.ORES)
                    || stack.getItem() instanceof BlockItem block && block.getBlock().defaultBlockState().is(Tags.Blocks.ORES)) {
                iterator.remove();
            }
        }
    }
}
