// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.rules.r1.R1InteractionRules;
import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * interactionUpdates: while the rule is off, the three player interaction entry points run with
 * block updates suppressed.
 *
 * <p>Upstream sets Carpet's {@code impendingFillSkipUpdates} thread-local around
 * {@code useItemOn}/{@code useItem}/{@code handleBlockBreakAction}; this port's update-suppression
 * flag is {@link R1InteractionRules#fillSkipUpdates()} (the r1 interaction area owns the
 * {@code fillUpdates} consumers), so the begin/end pair nests instead of clobbering an outer
 * suppression.</p>
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImpl_interactionUpdatesMixin {

    private static final ThreadLocal<Boolean> NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "handleUseItemOn", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;useItemOn(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            shift = At.Shift.BEFORE))
    private void neoforgeCarpet$beforeBlockInteracted(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES.set(
                R1InteractionRules.beginFillSkipUpdates(!CarpetSettings.interactionUpdates.value()));
    }

    @Inject(method = "handleUseItemOn", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;useItemOn(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            shift = At.Shift.AFTER))
    private void neoforgeCarpet$afterBlockInteracted(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        R1InteractionRules.endFillSkipUpdates(NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES.get());
    }

    @Inject(method = "handleUseItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;useItem(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            shift = At.Shift.BEFORE))
    private void neoforgeCarpet$beforeItemInteracted(ServerboundUseItemPacket packet, CallbackInfo ci) {
        NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES.set(
                R1InteractionRules.beginFillSkipUpdates(!CarpetSettings.interactionUpdates.value()));
    }

    @Inject(method = "handleUseItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;useItem(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            shift = At.Shift.AFTER))
    private void neoforgeCarpet$afterItemInteracted(ServerboundUseItemPacket packet, CallbackInfo ci) {
        R1InteractionRules.endFillSkipUpdates(NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES.get());
    }

    @Inject(method = "handlePlayerAction", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;handleBlockBreakAction(Lnet/minecraft/core/BlockPos;Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket$Action;Lnet/minecraft/core/Direction;II)V",
            shift = At.Shift.BEFORE))
    private void neoforgeCarpet$beforeBlockBroken(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES.set(
                R1InteractionRules.beginFillSkipUpdates(!CarpetSettings.interactionUpdates.value()));
    }

    @Inject(method = "handlePlayerAction", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;handleBlockBreakAction(Lnet/minecraft/core/BlockPos;Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket$Action;Lnet/minecraft/core/Direction;II)V",
            shift = At.Shift.AFTER))
    private void neoforgeCarpet$afterBlockBroken(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        R1InteractionRules.endFillSkipUpdates(NEOFORGE_CARPET$PREVIOUS_SKIP_UPDATES.get());
    }
}
