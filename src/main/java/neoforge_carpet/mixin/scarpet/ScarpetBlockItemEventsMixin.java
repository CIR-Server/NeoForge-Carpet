package neoforge_carpet.mixin.scarpet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_PLACES_BLOCK;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_PLACING_BLOCK;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * BlockItem is used by real players and fake players alike, so both are covered here.
 */
@Mixin(BlockItem.class)
public abstract class ScarpetBlockItemEventsMixin {
    @Inject(method = "placeBlock", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$placingBlock(BlockPlaceContext context, BlockState placementState,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (context.getPlayer() instanceof ServerPlayer player
                && PLAYER_PLACING_BLOCK.isNeeded()
                && PLAYER_PLACING_BLOCK.onBlockPlaced(player, context.getClickedPos(), context.getHand(), context.getItemInHand())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "place", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;setPlacedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V",
            shift = At.Shift.AFTER
    ))
    private void neoforgeCarpet$placesBlock(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getPlayer() instanceof ServerPlayer player && PLAYER_PLACES_BLOCK.isNeeded()) {
            PLAYER_PLACES_BLOCK.onBlockPlaced(player, context.getClickedPos(), context.getHand(), context.getItemInHand());
        }
    }
}
