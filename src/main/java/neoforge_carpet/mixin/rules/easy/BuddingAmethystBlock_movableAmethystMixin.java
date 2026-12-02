// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Only vanilla budding amethyst is handled here. Modded budding blocks (AE2, ExtendedAE, AE2LT,
// applied generators, NeoEcoAE, extendedae_plus) ship their own loot tables and therefore need
// only the piston reaction change in BlockBehaviourBlockStateBase_mixin; they have no block entity
// (checked against the pack jars), so no movable-BE joint work is required for them.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BuddingAmethystBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BuddingAmethystBlock.class)
abstract class BuddingAmethystBlock_movableAmethystMixin extends Block {
    protected BuddingAmethystBlock_movableAmethystMixin(Properties properties) {
        super(properties);
    }

    // Vanilla budding amethyst has an empty loot table. Dropping the block from playerDestroy
    // keeps the behaviour independent from loot-table reloads, exactly like upstream.
    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                              BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!CarpetSettings.movableAmethyst.value() || !(tool.getItem() instanceof PickaxeItem)) {
            return;
        }
        Holder<Enchantment> silkTouch = level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.SILK_TOUCH);
        if (EnchantmentHelper.getItemEnchantmentLevel(silkTouch, tool) > 0) {
            popResource(level, pos, Items.BUDDING_AMETHYST.getDefaultInstance());
        }
    }
}
