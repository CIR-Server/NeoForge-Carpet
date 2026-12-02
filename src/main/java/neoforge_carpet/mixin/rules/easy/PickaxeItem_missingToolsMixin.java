// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PickaxeItem.class)
abstract class PickaxeItem_missingToolsMixin extends DiggerItem {
    protected PickaxeItem_missingToolsMixin(Tier tier, TagKey<Block> blocks, Properties properties) {
        super(tier, blocks, properties);
    }

    // missingTools: pickaxes mine glass-like blocks at their stone mining speed, i.e. as if the
    // glass block had a proper tool. Vanilla calls this from the generic item destroy path.
    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (CarpetSettings.missingTools.value() && state.getSoundType() == SoundType.GLASS) {
            Tool tool = stack.get(DataComponents.TOOL);
            return tool != null
                    ? tool.getMiningSpeed(Blocks.STONE.defaultBlockState())
                    : super.getDestroySpeed(stack, state);
        }
        return super.getDestroySpeed(stack, state);
    }
}
