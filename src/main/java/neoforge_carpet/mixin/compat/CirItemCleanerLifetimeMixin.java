package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.compat.CirCleanupTracking;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.metrics.lifetime.LifetimeTracker.Removal;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.cleanup.ItemCleaner", remap = false)
abstract class CirItemCleanerLifetimeMixin {
    @WrapOperation(method = "cleanup(Lnet/minecraft/server/MinecraftServer;Z)I", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private static void neoforgeCarpet$recordRecovery(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, CirCleanupTracking.recoveryReason());
        original.call(entity);
    }

    @WrapOperation(method = "forceCleanup", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private static void neoforgeCarpet$recordForceCleanup(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, Removal.CIR_FORCE_CLEANUP);
        original.call(entity);
    }
}
