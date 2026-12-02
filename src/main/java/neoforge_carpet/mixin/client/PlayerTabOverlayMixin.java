package neoforge_carpet.mixin.client;

import neoforge_carpet.client.PlayerListHudAccess;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// Adapted from Fabric Carpet's PlayerTabOverlayMixin (see NOTICE.md).
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin implements PlayerListHudAccess {
    @Shadow private Component footer;
    @Shadow private Component header;

    @Override
    public boolean neoforgeCarpet$hasFooterOrHeader() {
        return footer != null || header != null;
    }
}
