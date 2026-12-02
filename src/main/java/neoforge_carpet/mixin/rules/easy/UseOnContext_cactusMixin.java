// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.helpers.BlockRotator;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** flippinCactus: placing with a cactus in the offhand uses the opposite horizontal direction. */
@Mixin(UseOnContext.class)
public class UseOnContext_cactusMixin {
    @Redirect(method = "getHorizontalDirection", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getDirection()Lnet/minecraft/core/Direction;"
    ))
    private Direction neoforgeCarpet$flippedFacing(Player player) {
        Direction direction = player.getDirection();
        return BlockRotator.flippinEligibility(player) ? direction.getOpposite() : direction;
    }
}
