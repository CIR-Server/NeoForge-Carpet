// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.helpers.BlockRotator;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.HopperBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** flippinCactus: a placed hopper points away from the clicked face while the offhand holds a cactus. */
@Mixin(HopperBlock.class)
public class HopperBlock_cactusMixin {
    @Redirect(method = "getStateForPlacement", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/context/BlockPlaceContext;getClickedFace()Lnet/minecraft/core/Direction;"
    ))
    private Direction neoforgeCarpet$flippedClickedFace(BlockPlaceContext context) {
        if (BlockRotator.flippinEligibility(context.getPlayer())) {
            return context.getClickedFace().getOpposite();
        }
        return context.getClickedFace();
    }
}
