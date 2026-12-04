package neoforge_carpet.mixin.rules.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.inventory.VanillaStackSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
abstract class MenuStackSyncMixin {
    @WrapOperation(method = "initMenu", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;setSynchronizer(Lnet/minecraft/world/inventory/ContainerSynchronizer;)V"))
    private void neoforgeCarpet$syncVanillaStackLimits(AbstractContainerMenu menu, ContainerSynchronizer sync,
                                                        Operation<Void> original) {
        original.call(menu, VanillaStackSync.wrap((ServerPlayer) (Object) this, menu, sync));
    }
}
