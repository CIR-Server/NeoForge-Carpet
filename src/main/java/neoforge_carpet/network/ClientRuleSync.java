package neoforge_carpet.network;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.rules.inventory.VanillaStackSync;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps the client-side copy of client-only rules in sync.
 *
 * <p>Carpet rules such as {@code fogOff}, {@code structureBlockOutlineDistance} and the creative
 * flight values are read by client mixins, but their authoritative value is in the server config.
 * The server sends a snapshot on login and after every change; the client caches it and mixins
 * prefer the cached value over their local default.</p>
 */
public final class ClientRuleSync {
    private static final List<Setting<?>> CLIENT_RULES = List.of(
            CarpetSettings.fogOff,
            CarpetSettings.createContraptionSpeedLimit,
            CarpetSettings.ceiPrinterNoExperienceCost,
            CarpetSettings.structureBlockOutlineDistance,
            CarpetSettings.structureBlockLimit,
            CarpetSettings.creativeFlySpeed,
            CarpetSettings.creativeFlyDrag,
            CarpetSettings.creativeNoClip,
            CarpetSettings.infernalMobsBossBar,
            CarpetSettings.apothBossSpawnerBreakable,
            CarpetSettings.smoothClientAnimations,
            CarpetSettings.stackableShulkerBoxes,
            CarpetSettings.compressedEggs,
            CarpetSettings.compressedPearl,
            CarpetSettings.compressedBucket);
    private static boolean initialized;

    private ClientRuleSync() {
    }

    public static void register(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(NeoForgeCarpet.NETWORK_VERSION).optional()
                .playToClient(ClientRulesPayload.TYPE, ClientRulesPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(
                                () -> ClientRuleCache.apply(payload.values()))));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            // Peers with Hi get their first snapshot when Hello confirms support.
            if (event.getEntity() instanceof ServerPlayer player
                    && !(player.connection.hasChannel(ServerHiPayload.TYPE)
                    && player.connection.hasChannel(ClientVersionPayload.TYPE))) {
                send(player);
            }
        });
        for (Setting<?> rule : CLIENT_RULES) {
            boolean stackRule = rule == CarpetSettings.stackableShulkerBoxes || rule == CarpetSettings.compressedEggs
                    || rule == CarpetSettings.compressedPearl || rule == CarpetSettings.compressedBucket;
            rule.onChange(value -> broadcast(stackRule));
        }
    }

    private static Map<String, String> snapshot() {
        Map<String, String> values = new LinkedHashMap<>();
        for (Setting<?> rule : CLIENT_RULES) {
            values.put(rule.name, rule.asString());
        }
        return values;
    }

    public static void send(ServerPlayer player) {
        if (player.connection.hasChannel(ClientRulesPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new ClientRulesPayload(snapshot()));
        }
    }

    public static void broadcast() {
        broadcast(false);
    }

    private static void broadcast(boolean refreshStackPreviews) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                send(player);
                if (refreshStackPreviews && VanillaStackSync.needsPreview(player)) {
                    player.containerMenu.broadcastFullState();
                }
            }
        });
    }
}
