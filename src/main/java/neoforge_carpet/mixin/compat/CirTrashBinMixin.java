package neoforge_carpet.mixin.compat;

import java.util.List;
import neoforge_carpet.compat.CirRecoveryBin;
import neoforge_carpet.compat.CirRecoveryItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.cleanup.TrashBin", remap = false)
abstract class CirTrashBinMixin implements CirRecoveryBin {
    @Shadow @Final @Mutable private List<ItemStack> items;
    @Shadow @Final private long createdAt;
    @Shadow @Final private int durationSeconds;

    @Inject(method = "setInstance", at = @At("HEAD"), require = 0)
    private static void neoforgeCarpet$mergeRecovery(@Coerce Object bin, CallbackInfo ci) {
        if (bin instanceof CirRecoveryBin recovery) {
            recovery.neoforgeCarpet$retainRecoveryBatches();
        } else if (bin == null) {
            CirRecoveryItems.clearSession();
        }
    }

    @Override
    public void neoforgeCarpet$retainRecoveryBatches() {
        if (!(items instanceof CirRecoveryItems)) {
            items = CirRecoveryItems.append(items, createdAt + 1000L * durationSeconds);
        }
    }

    @Override
    public boolean neoforgeCarpet$hasRecoveryBatches() {
        return items instanceof CirRecoveryItems;
    }

    @Inject(method = "clear", at = @At("HEAD"), require = 0)
    private static void neoforgeCarpet$releaseRecovery(CallbackInfo ci) {
        CirRecoveryItems.clearSession();
    }

    @Inject(method = "isExpired", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$checkBatchExpiry(CallbackInfoReturnable<Boolean> cir) {
        if (items instanceof CirRecoveryItems recovery) {
            cir.setReturnValue(recovery.isExpired());
        }
    }

    @Inject(method = "getRemainingSeconds", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$timeUntilFinalExpiry(CallbackInfoReturnable<Integer> cir) {
        if (items instanceof CirRecoveryItems recovery) {
            cir.setReturnValue(recovery.remainingSeconds());
        }
    }

    @Inject(method = "claimItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$keepUnclaimedRemainder(int index, ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (!(items instanceof CirRecoveryItems)) {
            return;
        }
        if (index < 0 || index >= items.size()) {
            cir.setReturnValue(false);
            return;
        }
        ItemStack available = items.get(index);
        if (available.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }
        ItemStack remainder = available.copy();
        player.getInventory().add(remainder);
        boolean transferred = remainder.getCount() < available.getCount();
        if (transferred) {
            items.set(index, remainder.isEmpty() ? ItemStack.EMPTY : remainder);
        }
        cir.setReturnValue(transferred);
    }
}
