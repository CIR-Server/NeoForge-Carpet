package neoforge_carpet.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
import neoforge_carpet.script.annotation.AnnotationParser;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

public final class CarpetKubeJsPlugin implements KubeJSPlugin {
    @Override
    public void registerEvents(EventGroupRegistry registry) {
        if (supportsKubeJs() && ModList.get().isLoaded("rhino")) {
            registry.register(ScarpetKubeJsBridge.EVENTS);
            AnnotationParser.parseFunctionClass(ScarpetKubeJsBridge.class);
            NeoForge.EVENT_BUS.addListener(ScarpetKubeJsBridge::notifyOnLogin);
        }
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER && supportsKubeJs()) {
            bindings.add("CarpetBots", CarpetBots.class);
        }
    }

    private static boolean supportsKubeJs() {
        // KubeJS 1.21.1 uses versions of the form 2101.7.x.
        return ModList.get().getModContainerById("kubejs")
                .map(mod -> mod.getModInfo().getVersion().getMinorVersion() >= 7).orElse(false);
    }
}
