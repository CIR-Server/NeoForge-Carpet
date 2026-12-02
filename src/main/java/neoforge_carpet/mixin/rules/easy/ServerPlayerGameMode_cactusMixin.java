// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.helpers.BlockRotator;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** flippinCactus: right-clicking a block while holding a cactus rotates/flips it. */
@Mixin(ServerPlayerGameMode.class)
public class ServerPlayerGameMode_cactusMixin {
    @Redirect(method = "useItemOn", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/ItemInteractionResult;"
    ))
    private ItemInteractionResult neoforgeCarpet$flipWithCactus(BlockState blockState, ItemStack stack, Level level,
                                                               Player player, InteractionHand hand,
                                                               BlockHitResult hit) {
        if (BlockRotator.flipBlockWithCactus(blockState, level, player, hand, hit)) {
            return ItemInteractionResult.SUCCESS;
        }
        return blockState.useItemOn(stack, level, player, hand, hit);
    }
}
