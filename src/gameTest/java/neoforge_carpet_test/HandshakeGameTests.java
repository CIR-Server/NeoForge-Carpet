package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.network.ClientRulesPayload;
import neoforge_carpet.network.ClientVersionPayload;
import neoforge_carpet.network.ClientVersionTracker;
import neoforge_carpet.network.ClientVersionTracker.Status;
import neoforge_carpet.network.ServerHiPayload;
import neoforge_carpet.network.InfernalBossPayload;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.payload.ModdedNetworkQueryComponent;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.PayloadRegistration;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class HandshakeGameTests {
    private static final class Peer extends ServerGamePacketListenerImpl {
        final List<String> messages = new ArrayList<>();
        final List<ClientboundSystemChatPacket> chat = new ArrayList<>();
        final List<ServerHiPayload> requests = new ArrayList<>();
        int snapshots;

        private static Connection connectionForTest() {
            var connection = new Connection(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(new EmbeddedChannel());
            return connection;
        }

        Peer(ServerPlayer player, boolean installed, boolean supportsHi) {
            super(player.server, connectionForTest(), player, new CommonListenerCookie(player.getGameProfile(), 0,
                    player.clientInformation(), false, ConnectionType.NEOFORGE));
            var channels = List.of(ClientVersionPayload.TYPE.id(), ClientRulesPayload.TYPE.id(), ServerHiPayload.TYPE.id())
                    .stream().filter(id -> installed && (supportsHi || !id.equals(ServerHiPayload.TYPE.id())))
                    .collect(Collectors.toMap(id -> id, id -> new NetworkChannel(id, "1.1.0")));
            ChannelAttributes.setPayloadSetup(getConnection(), new NetworkPayloadSetup(Map.of(ConnectionProtocol.PLAY, channels)));
        }

        @Override public void send(Packet<?> packet) {
            send(packet, null);
        }

        @Override public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundSystemChatPacket message) {
                messages.add(message.content().getString());
                chat.add(message);
            }
            if (packet instanceof ClientboundCustomPayloadPacket custom) {
                if (custom.payload() instanceof ServerHiPayload hi) requests.add(hi);
                if (custom.payload() instanceof ClientRulesPayload) snapshots++;
            }
        }

        void deliver(ClientVersionPayload hello) {
            var buffer = Unpooled.buffer();
            try {
                ClientVersionPayload.STREAM_CODEC.encode(buffer, hello);
                NetworkRegistry.handleModdedPayload(this, new ServerboundCustomPayloadPacket(
                        ClientVersionPayload.STREAM_CODEC.decode(buffer)));
            } finally {
                buffer.release();
            }
        }

        void replyToHi(boolean failSend) throws Exception {
            var context = (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),
                    new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> {
                        if (method.getName().equals("listener")) return this;
                        if (method.getName().equals("reply")) {
                            if (failSend) throw new IllegalStateException("Transient send failure");
                            deliver((ClientVersionPayload) args[0]);
                            return null;
                        }
                        throw new UnsupportedOperationException(method.getName());
                    });
            var buffer = Unpooled.buffer();
            try {
                ServerHiPayload.STREAM_CODEC.encode(buffer, requests.getLast());
                var handle = ServerHiPayload.class.getDeclaredMethod("handle", ServerHiPayload.class, IPayloadContext.class);
                handle.setAccessible(true);
                handle.invoke(null, ServerHiPayload.STREAM_CODEC.decode(buffer), context);
            } finally {
                buffer.release();
            }
        }
    }

    private static void event(String name, Object event) throws Exception {
        var method = ClientVersionTracker.class.getDeclaredMethod(name, event.getClass());
        method.setAccessible(true);
        method.invoke(null, event);
    }

    private static void advance(ServerPlayer player, int ticks) throws Exception {
        for (int i = 0; i < ticks; i++) {
            player.tickCount++;
            event("onTick", new PlayerTickEvent.Post(player));
        }
    }

    private static void checkVersion(GameTestHelper test, Peer peer, String expected) {
        peer.messages.clear();
        peer.player.server.getCommands().performPrefixedCommand(peer.player.createCommandSourceStack().withPermission(0),
                "carpet version");
        String message = String.join(" ", peer.messages);
        test.assertTrue(message.contains(ClientVersionPayload.localVersion()) && message.contains(expected),
                "Version response " + message + " missing " + expected);
        System.out.println("[Version] " + message);
    }

    private static void fog(Peer peer) {
        CarpetSettings.fogOff.applyForSession(false);
        peer.messages.clear();
        peer.player.server.getCommands().performPrefixedCommand(peer.player.createCommandSourceStack().withPermission(4),
                "carpet fogOff true");
    }

    @GameTest(template = "hopper_counter", batch = "client_hello")
    public static void retriesAndLateHello(GameTestHelper test) throws Exception {
        var level = test.getLevel();
        var output = new PortGameTests.RecordingSource();
        var console = level.getServer().createCommandSourceStack().withSource(output);
        level.getServer().getCommands().performPrefixedCommand(console, "carpet version");
        test.assertTrue(output.contains("NeoForge Carpet " + ClientVersionPayload.localVersion()), "Console version");
        var profile = new GameProfile(UUID.randomUUID(), "HelloTest");
        boolean old = CarpetSettings.fogOff.value();
        for (String mode : List.of("missing", "retry", "timeout", "legacy", "old")) {
            var player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
            boolean hi = !mode.equals("legacy") && !mode.equals("missing");
            var peer = new Peer(player, !mode.equals("missing"), hi);
            try {
                event("onLogin", new PlayerEvent.PlayerLoggedInEvent(player));
                test.assertTrue(peer.requests.size() == (hi ? 1 : 0), "Wrong Hi on login " + mode);
                test.assertTrue(ClientVersionTracker.version(player) == null, "Reused previous session");
                var language = CarpetLanguage.forPlayer(player);
                if (mode.equals("missing")) {
                    checkVersion(test, peer, language.string("version.unavailable"));
                    advance(player, 300);
                    fog(peer);
                    test.assertTrue(ClientVersionTracker.status(player) == Status.NO_CHANNEL
                            && !CarpetSettings.fogOff.value() && peer.requests.isEmpty(), "Unmodded peer");
                } else if (mode.equals("legacy")) {
                    advance(player, 300);
                    checkVersion(test, peer, language.string("version.unreported"));
                    fog(peer);
                    test.assertTrue(CarpetSettings.fogOff.value() && ClientVersionTracker.version(player) == null,
                            "Missing legacy report disabled a negotiated client");
                    peer.deliver(new ClientVersionPayload("1.1.0fix", "minecraft,create,create"));
                    checkVersion(test, peer, "1.1.0fix");
                    advance(player, 300);
                    test.assertTrue(ClientVersionTracker.compatible(player) && ClientVersionTracker.hasMod(player, "create")
                            && peer.requests.isEmpty(), "Existing one-way report rejected");
                } else if (mode.equals("old")) {
                    peer.deliver(new ClientVersionPayload("1.0.7", "minecraft"));
                    checkVersion(test, peer, language.text("version.old", "1.0.7").getString());
                    fog(peer);
                    test.assertTrue(ClientVersionTracker.status(player) == Status.TOO_OLD
                            && !CarpetSettings.fogOff.value(), "Old client allowed");
                } else {
                    peer.replyToHi(true);
                    advance(player, 100);
                    checkVersion(test, peer, language.string("version.waiting"));
                    fog(peer);
                    test.assertTrue(peer.requests.size() == 3 && ClientVersionTracker.status(player) == Status.WAITING
                            && !CarpetSettings.fogOff.value() && !peer.messages.isEmpty()
                            && ClientVersionTracker.failureKey(player).equals("rules.client_carpet_waiting"), "Pending reported as old");
                    advance(player, mode.equals("retry") ? 30 : 260);
                    if (mode.equals("timeout")) {
                        checkVersion(test, peer, language.string("version.timeout"));
                        test.assertTrue(ClientVersionTracker.status(player) == Status.TIMED_OUT
                                && peer.requests.size() == 3, "Wait was not bounded");
                    }
                    peer.replyToHi(false);
                    checkVersion(test, peer, language.text("version.client", ClientVersionPayload.localVersion()).getString());
                    fog(peer);
                    advance(player, 300);
                    test.assertTrue(ClientVersionTracker.compatible(player) && ClientVersionTracker.hasMod(player, "neoforge_carpet")
                            && CarpetSettings.fogOff.value() && peer.requests.size() == 3 && peer.snapshots == 1,
                            "Late Hello failed or duplicate snapshot");
                }
                System.out.println("[Handshake] " + mode + " status=" + ClientVersionTracker.status(player)
                        + " Hi=" + peer.requests.size() + " snapshots=" + peer.snapshots);
            } finally {
                event("onLogout", new PlayerEvent.PlayerLoggedOutEvent(player));
                test.assertTrue(ClientVersionTracker.version(player) == null, "Leaked login");
                ((EmbeddedChannel) peer.getConnection().channel()).finishAndReleaseAll();
                CarpetSettings.fogOff.applyForSession(old);
            }
        }
        test.succeed();
    }

    // GameTest advances simulated ticks faster than wall time. Age only the test connection.
    private static void ageLogin(ServerPlayer player, long seconds) throws Exception {
        var method = ClientVersionTracker.class.getDeclaredMethod("session", ServerPlayer.class);
        method.setAccessible(true);
        var session = method.invoke(null, player);
        var joined = session.getClass().getDeclaredField("joinedAt");
        joined.setAccessible(true);
        joined.setLong(session, System.nanoTime() - java.util.concurrent.TimeUnit.SECONDS.toNanos(seconds));
    }

    @GameTest(template = "hopper_counter", batch = "client_hello")
    public static void upgradeNoticeNeedsConfirmedOlderVersion(GameTestHelper test) throws Exception {
        var level = test.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "UpgradeTest");
        String current = ClientVersionPayload.localVersion();
        String expected = "[Carpet]客户端版本较低，请及时升级以启用最新客户端功能，服务端当前版本" + current + "。";
        record Case(String version, boolean hi, boolean late, boolean notifyPlayer) {}
        for (var scenario : List.of(
                new Case(null, false, false, false),         // no Carpet
                new Case("", false, false, false),           // legacy channels only
                new Case("", true, false, false),            // no reply
                new Case("1.0.7", false, false, false),
                new Case("1.1.0", false, false, false),
                new Case("1.1.0fix", false, false, true),
                new Case("1.1.1", false, true, true),
                new Case("1.2.1", true, true, true),
                new Case("1.3.0beta", true, false, true),
                new Case("1.2.1-unknown", true, false, false),
                new Case(current, true, false, false),
                new Case(current + "+local", true, false, false),
                new Case("99.0.0", true, false, false))) {
            var player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
            CarpetLanguage.setPreference(player, CarpetLanguage.byCode("zh_cn"));
            var peer = new Peer(player, scenario.version() != null, scenario.hi());
            try {
                event("onLogin", new PlayerEvent.PlayerLoggedInEvent(player));
                if (scenario.version() != null) {
                    if (scenario.late()) {
                        ageLogin(player, 6);
                        advance(player, 220);
                        test.assertTrue(peer.chat.isEmpty(), "No message before a late Hello");
                    } else {
                        ageLogin(player, 4);
                    }
                    if (!scenario.version().isEmpty()) {
                        peer.deliver(new ClientVersionPayload(scenario.version(), "minecraft,neoforge_carpet"));
                    }
                    if (!scenario.late()) {
                        advance(player, 110);
                        test.assertTrue(peer.chat.isEmpty(), "Early notice " + scenario);
                        ageLogin(player, 5);
                    }
                }
                advance(player, 1);
                if (scenario.notifyPlayer()) {
                    test.assertTrue(peer.chat.size() == 1, "Expected one notice " + scenario);
                    var message = peer.chat.getFirst();
                    test.assertTrue(!message.overlay() && expected.equals(message.content().getString())
                            && ChatFormatting.YELLOW.getColor().equals(message.content().getStyle().getColor().getValue()),
                            "Expected yellow localized chat " + message);
                    peer.deliver(new ClientVersionPayload(scenario.version(), "minecraft,neoforge_carpet"));
                }
                advance(player, 300);
                test.assertTrue(peer.chat.size() == (scenario.notifyPlayer() ? 1 : 0), "Unexpected notice " + scenario);
            } finally {
                event("onLogout", new PlayerEvent.PlayerLoggedOutEvent(player));
                ((EmbeddedChannel) peer.getConnection().channel()).finishAndReleaseAll();
            }
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "client_negotiation")
    public static void serverOffersOnlyKnownWireFormats(GameTestHelper test) throws Exception {
        var field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
        field.setAccessible(true);
        var registry = (Map<?, ?>) field.get(null);
        for (var mode : List.of("1.1.0fix", "1.1.1", "pre-version", "unsupported", "rc1", "current")) {
            var query = new EnumMap<ConnectionProtocol, Set<ModdedNetworkQueryComponent>>(ConnectionProtocol.class);
            registry.forEach((protocol, payloads) -> {
                var offers = new HashSet<ModdedNetworkQueryComponent>();
                for (var item : ((Map<?, ?>) payloads).values()) {
                    var c = new ModdedNetworkQueryComponent((PayloadRegistration<?>) item);
                    if (c.id().getNamespace().equals("neoforge_carpet") && !mode.equals("current")) {
                        // Neither RC1 nor any earlier client could advertise the new optional boss channel.
                        if (c.id().equals(InfernalBossPayload.TYPE.id())) continue;
                        if (mode.equals("rc1")) {
                            offers.add(c);
                            continue;
                        }
                        if (c.id().equals(ServerHiPayload.TYPE.id())) continue;
                        if (mode.equals("pre-version") && c.id().equals(ClientVersionPayload.TYPE.id())) continue;
                        if (!mode.equals("1.1.1")) {
                            c = new ModdedNetworkQueryComponent(c.id(), mode.equals("unsupported") ? "0.1.0" : "0.2.1",
                                    c.flow(), c.optional());
                        }
                    }
                    offers.add(c);
                }
                query.put((ConnectionProtocol) protocol, offers);
            });
            var connection = Peer.connectionForTest();
            var refused = new AtomicBoolean();
            var listener = (ServerConfigurationPacketListener) Proxy.newProxyInstance(
                    ServerConfigurationPacketListener.class.getClassLoader(), new Class<?>[]{ServerConfigurationPacketListener.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getConnection" -> connection;
                        case "getConnectionType" -> ConnectionType.NEOFORGE;
                        case "flow" -> PacketFlow.SERVERBOUND;
                        case "send" -> null;
                        case "disconnect" -> { refused.set(true); yield null; }
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
            try {
                NetworkRegistry.initializeNeoForgeConnection(listener, query);
                var channels = ChannelAttributes.getPayloadSetup(connection).getChannels(ConnectionProtocol.PLAY);
                var carpet = channels.values().stream().filter(c -> c.id().getNamespace().equals("neoforge_carpet")).toList();
                int expected = switch (mode) {
                    case "pre-version", "unsupported" -> 0;
                    case "current" -> net.neoforged.fml.ModList.get().isLoaded("infernalmobs") ? 7 : 6;
                    case "rc1" -> 6;
                    default -> 5;
                };
                test.assertTrue(channels.containsKey(InfernalBossPayload.TYPE.id()) == (expected == 7),
                        "Unexpected Infernal Mobs channel for " + mode);
                String protocol = mode.equals("1.1.0fix") ? "0.2.1" : "1.1.0";
                System.out.println("[Negotiation] " + mode + " refused=" + refused + " channels=" + carpet.size());
                test.assertTrue(refused.get() == mode.equals("unsupported") && carpet.size() == expected
                        && carpet.stream().allMatch(c -> protocol.equals(c.chosenVersion())), "Negotiation failed " + mode);
            } finally {
                ((EmbeddedChannel) connection.channel()).finishAndReleaseAll();
            }
        }
        test.succeed();
    }
}
