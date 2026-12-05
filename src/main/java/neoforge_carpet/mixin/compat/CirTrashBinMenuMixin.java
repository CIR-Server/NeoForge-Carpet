package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.cleanup.TrashBinMenu", remap = false)
abstract class CirTrashBinMenuMixin {
    @Shadow @Final private Player player;
    @Shadow private void refreshPage() {}
    @Unique private Object neoforgeCarpet$openedBin;

    @Coerce
    @WrapOperation(method = {"refreshPage", "clicked", "stillValid"}, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/cirserver/createciraddition/cleanup/TrashBin;getInstance()Lcom/cirserver/createciraddition/cleanup/TrashBin;"))
    private Object neoforgeCarpet$keepOpenedBin(Operation<Object> original) {
        if (!(player instanceof ServerPlayer)) {
            return original.call();
        }
        if (neoforgeCarpet$openedBin == null) {
            neoforgeCarpet$openedBin = original.call();
        }
        return neoforgeCarpet$openedBin;
    }

    @Inject(method = "clicked", at = @At("RETURN"), require = 0)
    private void neoforgeCarpet$refreshRemainingItems(int slot, int button, ClickType click, Player clicker, CallbackInfo ci) {
        if (clicker instanceof ServerPlayer && slot >= 0 && slot < 45) {
            var menu = (AbstractContainerMenu) (Object) this;
            if (menu.stillValid(clicker)) {
                refreshPage();
                menu.broadcastChanges();
            }
        }
    }
}
