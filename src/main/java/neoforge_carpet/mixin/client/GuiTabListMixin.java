package neoforge_carpet.mixin.client;

import neoforge_carpet.client.PlayerListHudAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Adapted from Fabric Carpet's Gui_tablistMixin (see NOTICE.md).
@Mixin(Gui.class)
abstract class GuiTabListMixin {
    @Shadow @Final private PlayerTabOverlay tabList;

    @Redirect(method = "renderTabList", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;isLocalServer()Z"))
    private boolean neoforgeCarpet$localServerWithoutTabText(Minecraft client) {
        return client.isLocalServer() && !((PlayerListHudAccess) tabList).neoforgeCarpet$hasFooterOrHeader();
    }
}
