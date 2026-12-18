package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import neoforge_carpet.compat.CreateIdleRetry;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.funnel.FunnelBlockEntity", remap = false)
abstract class CreateBeltFunnelRetryMixin {
    @Unique private static final String CARPET_EXTRACT =
            "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/InvManipulationBehaviour;"
            + "extract(Lcom/simibubi/create/foundation/item/ItemHelper$ExtractionCountMode;ILjava/util/function/Predicate;)Lnet/minecraft/world/item/ItemStack;";
    @Unique private CreateIdleRetry carpet$retry;

    // Let Create check mode, cooldown, inventory version and belt occupancy first.
    // Returning an artificial empty stack here would poison its version tracker.
    @Inject(method = "activateExtractingBeltFunnel", cancellable = true, require = 0,
            at = @At(value = "INVOKE", target = CARPET_EXTRACT))
    private void carpet$delayFailedScan(CallbackInfo ci) {
        var funnel = (FunnelBlockEntity) (Object) this;
        if (!CarpetSettings.createBetterFunnel.value() || !(funnel.getLevel() instanceof ServerLevel level)
                || funnel.isVirtual()) {
            carpet$retry = null;
            return;
        }
        if (carpet$retry == null) carpet$retry = new CreateIdleRetry();
        if (carpet$retry.defer(level.getGameTime(), funnel.getBlockState())) ci.cancel();
    }

    @ModifyExpressionValue(method = "activateExtractingBeltFunnel", require = 0,
            at = @At(value = "INVOKE", target = CARPET_EXTRACT))
    private ItemStack carpet$countMiss(ItemStack extracted) {
        if (carpet$retry != null) carpet$retry.record(extracted.isEmpty());
        return extracted;
    }
}
