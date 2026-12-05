package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.compat.CirCleanupTracking;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.monitor.MsptMonitor", remap = false)
abstract class CirAutomaticCleanupMixin {
    @WrapOperation(method = "autoCleanup", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/cirserver/createciraddition/cleanup/ItemCleaner;cleanup(Lnet/minecraft/server/MinecraftServer;)I"))
    private static int neoforgeCarpet$trackAutomaticCleanup(MinecraftServer server, Operation<Integer> original) {
        return CirCleanupTracking.automatic(() -> original.call(server));
    }
}
