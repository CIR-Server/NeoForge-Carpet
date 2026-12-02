package neoforge_carpet.compat.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
import net.neoforged.fml.ModList;

public final class CarpetKubeJsPlugin implements KubeJSPlugin {
    @Override
    public void registerBindings(BindingRegistry bindings) {
        // KubeJS 1.21.1 uses versions of the form 2101.7.x.
        boolean supported = ModList.get().getModContainerById("kubejs")
                .map(mod -> mod.getModInfo().getVersion().getMinorVersion() >= 7).orElse(false);
        if (supported && bindings.type() == ScriptType.SERVER) {
            bindings.add("CarpetBots", CarpetBots.class);
        }
    }
}
