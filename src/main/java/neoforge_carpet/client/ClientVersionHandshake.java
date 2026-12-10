package neoforge_carpet.client;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.network.ClientVersionPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.stream.Collectors;

@EventBusSubscriber(modid = NeoForgeCarpet.MOD_ID, value = Dist.CLIENT)
public final class ClientVersionHandshake {
    private static boolean pending;

    private ClientVersionHandshake() {
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        pending = true;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!pending) {
            return;
        }
        pending = false;
        String version = ModList.get().getModContainerById(NeoForgeCarpet.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("0");
        String mods = ModList.get().getMods().stream()
                .map(info -> info.getModId())
                .collect(Collectors.joining(","));
        try {
            PacketDistributor.sendToServer(new ClientVersionPayload(version, mods));
        } catch (RuntimeException exception) {
            // Servers without NeoForge Carpet do not register this payload.
            // NeoForge throws before sending; swallow it so the player stays connected.
            NeoForgeCarpet.LOGGER.debug("Client version payload not accepted by server", exception);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = false;
    }
}
