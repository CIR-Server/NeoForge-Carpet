package neoforge_carpet.mixin.rules.pvp;

import java.nio.file.Path;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DedicatedServerSettings.class)
public interface DedicatedSettingsAccess {
    @Accessor("source")
    Path neoforgeCarpet$source();

    @Accessor("properties")
    void neoforgeCarpet$setProperties(DedicatedServerProperties properties);
}
