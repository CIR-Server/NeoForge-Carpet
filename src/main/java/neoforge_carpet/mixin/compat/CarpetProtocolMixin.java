package neoforge_carpet.mixin.compat;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.network.ClientRulesPayload;
import neoforge_carpet.network.ClientVersionPayload;
import neoforge_carpet.network.CreateDeckMotionPayload;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.player.BotInventoryUi;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.negotiation.NegotiableNetworkComponent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;
import java.util.Set;

/** Offer the known 1.1.0 wire format per connection. Leave NeoForge's validation and global registry intact. */
@Mixin(value = NetworkRegistry.class, remap = false)
abstract class CarpetProtocolMixin {
    @ModifyArg(method = "initializeNeoForgeConnection(Lnet/minecraft/network/protocol/configuration/ServerConfigurationPacketListener;Ljava/util/Map;)V",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/network/negotiation/NetworkComponentNegotiator;negotiate(Ljava/util/List;Ljava/util/List;)Lnet/neoforged/neoforge/network/negotiation/NegotiationResult;"),
            index = 0, require = 0)
    private static List<NegotiableNetworkComponent> carpet$offerSupportedProtocol(
            List<NegotiableNetworkComponent> server, List<NegotiableNetworkComponent> client) {
        String legacy = "0.2.1";
        var offered = client.stream().filter(c -> c.id().getNamespace().equals(NeoForgeCarpet.MOD_ID)).toList();
        if (offered.isEmpty() || offered.stream().anyMatch(c -> !c.optional() || !legacy.equals(c.version()))) {
            return server;
        }
        // These five codecs are identical in 1.1.0fix and 1.1.1. Never extend this to future payloads implicitly.
        Set<ResourceLocation> known = Set.of(ClientRulesPayload.TYPE.id(), ClientVersionPayload.TYPE.id(),
                BotInventoryUi.TYPE.id(), CreateDeckMotionPayload.TYPE.id(), ScarpetShapesPayload.TYPE.id());
        if (offered.stream().anyMatch(c -> !known.contains(c.id()))) return server;
        if (offered.stream().noneMatch(c -> c.id().equals(ClientVersionPayload.TYPE.id()))) {
            // Pre-1.1 clients lack version reporting. Keep the server-only experience for those peers.
            return server.stream().filter(c -> !c.optional() || !known.contains(c.id())).toList();
        }
        return server.stream().map(c -> c.optional() && known.contains(c.id())
                && "1.1.0".equals(c.version())
                ? new NegotiableNetworkComponent(c.id(), legacy, c.flow(), true) : c).toList();
    }
}
