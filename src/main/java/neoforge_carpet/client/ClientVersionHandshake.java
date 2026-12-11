package neoforge_carpet.client;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.network.ClientVersionPayload;
import neoforge_carpet.network.ServerHiPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Only servers predating Hi need a client-initiated Hello. */
@EventBusSubscriber(modid = NeoForgeCarpet.MOD_ID, value = Dist.CLIENT)
public final class ClientVersionHandshake {
    private static Connection pending;
    private static int age;

    private ClientVersionHandshake() {
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        pending = event.getConnection();
        age = 0;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (pending == null) return;
        int tick = ++age;
        if (tick != 1 && tick != 20 && tick != 60 && tick != 120) return;
        var listener = Minecraft.getInstance().getConnection();
        Connection expected = pending;
        if (tick == 120) pending = null;
        if (listener == null || listener.getConnection() != expected || !listener.hasChannel(ClientVersionPayload.TYPE)) {
            return;
        }
        if (listener.hasChannel(ServerHiPayload.TYPE)) {
            pending = null;
            return;
        }
        try {
            PacketDistributor.sendToServer(ClientVersionPayload.local());
            pending = null;
        } catch (RuntimeException failure) {
            NeoForgeCarpet.LOGGER.debug("Legacy Carpet Hello failed on tick {}", tick, failure);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = null;
    }
}
