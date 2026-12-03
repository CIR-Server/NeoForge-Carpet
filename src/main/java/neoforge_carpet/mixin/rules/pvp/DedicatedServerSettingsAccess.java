package neoforge_carpet.mixin.rules.pvp;

import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DedicatedServer.class)
public interface DedicatedServerSettingsAccess {
    @Accessor("settings")
    DedicatedServerSettings neoforgeCarpet$settings();
}
