package neoforge_carpet.mixin.rules.pvp;

import java.util.Properties;
import net.minecraft.server.dedicated.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Settings.class)
public interface ServerPropertiesAccess {
    @Invoker("cloneProperties")
    Properties neoforgeCarpet$copyProperties();
}
