package neoforge_carpet.client;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.network.ClientRuleCache;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = NeoForgeCarpet.MOD_ID, value = Dist.CLIENT)
public final class ClientRuleLifecycle {
    private ClientRuleLifecycle() {
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientRuleCache.clear();
        InfernalBossOverlay.clear();
    }
}
