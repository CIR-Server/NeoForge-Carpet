package neoforge_carpet.mixin.scarpet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_CLICKS_BLOCK;
import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_INTERACTS_WITH_BLOCK;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * ServerPlayerGameMode is where both packet driven and fake player action pack driven block
 * interaction ends up, so these hooks cover both.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ScarpetServerPlayerGameModeEventsMixin {
    @Shadow @Final protected ServerPlayer player;

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$clicksBlock(BlockPos pos, ServerboundPlayerActionPacket.Action action,
                                            Direction direction, int maxBuildHeight, int sequence, CallbackInfo ci) {
        if (action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK
                && PLAYER_CLICKS_BLOCK.isNeeded()
                && PLAYER_CLICKS_BLOCK.onBlockAction(player, pos, direction)) {
            ci.cancel();
        }
    }

    @Inject(method = "useItemOn", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/advancements/critereon/ItemUsedOnLocationTrigger;trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
            shift = At.Shift.BEFORE
    ))
    private void neoforgeCarpet$interactsWithBlock(ServerPlayer player, Level level, ItemStack stack,
                                                   InteractionHand hand, BlockHitResult hitResult,
                                                   CallbackInfoReturnable<InteractionResult> cir) {
        if (PLAYER_INTERACTS_WITH_BLOCK.isNeeded()) {
            PLAYER_INTERACTS_WITH_BLOCK.onBlockHit(player, hand, hitResult);
        }
    }
}
