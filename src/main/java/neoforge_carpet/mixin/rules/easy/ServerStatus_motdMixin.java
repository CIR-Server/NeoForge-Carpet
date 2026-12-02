// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// 1.21.1 NeoForge 21.1.267 has no ServerListPingEvent (checked against the NeoForge jars), so this
// stays a ServerStatus accessor mixin instead of an event listener.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerStatus.class)
abstract class ServerStatus_motdMixin {
    // customMOTD: "_" keeps server.properties. The accessor is read for every status response, so
    // a rule change applies to the next ping even though MinecraftServer caches the status object.
    @Inject(method = "description", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$customMotd(CallbackInfoReturnable<Component> cir) {
        String motd = CarpetSettings.customMOTD.value();
        if (!"_".equals(motd)) {
            cir.setReturnValue(Component.literal(motd));
            cir.cancel();
        }
    }
}
