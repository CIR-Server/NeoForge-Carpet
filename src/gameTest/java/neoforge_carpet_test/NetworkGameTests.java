package neoforge_carpet_test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import neoforge_carpet.network.ClientRulesPayload;
import neoforge_carpet.network.ClientVersionPayload;
import neoforge_carpet.network.ServerHiPayload;
import neoforge_carpet.player.BotInventoryUi;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.negotiation.NegotiableNetworkComponent;
import net.neoforged.neoforge.network.negotiation.NetworkComponentNegotiator;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistration;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NetworkGameTests {
    @GameTest(template = "hopper_counter")
    public static void enforcesCarpetNetworkVersion(GameTestHelper test) throws ReflectiveOperationException {
        var registryField = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
        registryField.setAccessible(true);
        Map<?, ?> registry = (Map<?, ?>) registryField.get(null);
        Map<?, ?> play = (Map<?, ?>) registry.get(ConnectionProtocol.PLAY);
        var ids = Set.of(ClientRulesPayload.TYPE.id(), BotInventoryUi.TYPE.id(),
                ClientVersionPayload.TYPE.id(), ServerHiPayload.TYPE.id());
        var current = ids.stream().map(id -> (PayloadRegistration<?>) play.get(id))
                .map(NegotiableNetworkComponent::new).toList();

        test.assertTrue(current.stream().allMatch(channel -> channel.version().equals("1.1.0") && channel.optional()),
                "The Carpet packets must advertise optional channels on protocol 1.1.0");
        var matching = NetworkComponentNegotiator.negotiate(current, current);
        test.assertTrue(matching.success() && matching.components().size() == current.size(),
                "Two new peers did not negotiate the Carpet channels");

        var beforeHi = current.stream().filter(c -> !c.id().equals(ServerHiPayload.TYPE.id())).toList();
        var previous = NetworkComponentNegotiator.negotiate(current, beforeHi);
        test.assertTrue(previous.success() && previous.components().size() == beforeHi.size()
                        && NetworkComponentNegotiator.negotiate(beforeHi, current).success(),
                "The optional Hi channel broke existing clients or servers");

        var legacy = current.stream()
                .map(channel -> new NegotiableNetworkComponent(channel.id(), "1", channel.flow(), true))
                .toList();
        var oldClient = NetworkComponentNegotiator.negotiate(current, legacy);
        var oldServer = NetworkComponentNegotiator.negotiate(legacy, current);
        test.assertTrue(!oldClient.success() && oldClient.failureReasons().keySet().equals(ids)
                        && !oldServer.success() && oldServer.failureReasons().keySet().equals(ids),
                "A modded peer advertising the previous Carpet protocol was accepted");

        var unmoddedClient = NetworkComponentNegotiator.negotiate(current, List.of());
        var unmoddedServer = NetworkComponentNegotiator.negotiate(List.of(), current);
        test.assertTrue(unmoddedClient.success() && unmoddedClient.components().isEmpty()
                        && unmoddedServer.success() && unmoddedServer.components().isEmpty(),
                "A peer with no Carpet channels lost the vanilla connection");
        test.succeed();
    }
}
