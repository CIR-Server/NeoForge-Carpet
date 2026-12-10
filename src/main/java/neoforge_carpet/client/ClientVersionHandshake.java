package neoforge_carpet.client;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.network.ClientVersionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.ConnectionProtocol;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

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
        Minecraft client = Minecraft.getInstance();
        var listener = client.getConnection();
        if (listener == null) {
            return;
        }
        var connection = listener.getConnection();
        if (connection == null) {
            return;
        }
        // Old servers do not register this payload. Sending it blindly makes
        // NeoForge reject the packet and disconnect the client.
        if (!NetworkRegistry.hasChannel(connection, ConnectionProtocol.PLAY, ClientVersionPayload.TYPE.id())) {
            return;
        }
        pending = false;
        String version = ModList.get().getModContainerById(NeoForgeCarpet.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("0");
        String mods = ModList.get().getMods().stream()
                .map(info -> info.getModId())
                .collect(Collectors.joining(","));
        PacketDistributor.sendToServer(new ClientVersionPayload(version, mods));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = false;
    }
}
