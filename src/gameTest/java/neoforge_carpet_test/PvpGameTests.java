package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.server.dedicated.DedicatedServerSettings;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PvpGameTests {
    @GameTest(template = "hopper_counter", batch = "pvp_damage")
    public static void capsFinalDamageAndCanDisablePvp(GameTestHelper test) throws ReflectiveOperationException {
        var server = test.getLevel().getServer();
        boolean previousPvp = server.isPvpAllowed();
        server.setPvpAllowed(true);
        try {
            var attacker = player(test, "DamageAttacker", "en_us");
            disableCriticalDamageBonus(attacker);
            var victim = player(test, "DamageVictim", "en_us");
            victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250);
            victim.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(50);
            var melee = test.getLevel().damageSources().playerAttack(attacker);

            run(test, "carpet limitedPVPDamage 40");
            run(test, "carpet limitedPVPDamage 41");
            test.assertTrue(CarpetSettings.limitedPVPDamage.value().equals("40"), "Accepted an unsupported damage cap");
            resetHealth(victim, 20);
            test.assertTrue(victim.hurt(melee, 100) && victim.getHealth() == 210 && victim.getAbsorptionAmount() == 0,
                    "PvP damage was not capped after absorption");

            resetHealth(victim, 20);
            test.assertTrue(victim.hurt(melee, 50) && victim.getHealth() == 220,
                    "Final damage under the cap was changed");

            var arrow = new Arrow(test.getLevel(), attacker, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            resetHealth(victim, 0);
            test.assertTrue(victim.hurt(test.getLevel().damageSources().arrow(arrow, attacker), 75) && victim.getHealth() == 210,
                    "The PvP rule did not cap a player's projectile damage");

            var mob = EntityType.ZOMBIE.create(test.getLevel());
            disableCriticalDamageBonus(mob);
            resetHealth(victim, 0);
            test.assertTrue(victim.hurt(test.getLevel().damageSources().mobAttack(mob), 75) && victim.getHealth() == 175,
                    "The PvP rule capped mob damage");

            run(test, "carpet limitedPVPDamage false");
            resetHealth(victim, 0);
            test.assertTrue(victim.hurt(melee, 100) && victim.getHealth() == 150, "Disabled cap still affected PvP");

            run(test, "carpet setDefault disablePVP true");
            resetHealth(victim, 0);
            test.assertTrue(!server.isPvpAllowed() && !victim.hurt(melee, 100) && victim.getHealth() == 250,
                    "disablePVP did not stop vanilla PvP");
            run(test, "carpet removeDefault disablePVP");
            test.assertTrue(server.isPvpAllowed(), "Removing disablePVP did not restore the server state");
        } finally {
            run(test, "carpet limitedPVPDamage false");
            run(test, "carpet disablePVP false");
            server.setPvpAllowed(previousPvp);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "pvp_control")
    public static void warnsAndKicksWithClientLanguage(GameTestHelper test) throws ReflectiveOperationException {
        var server = test.getLevel().getServer();
        var attacker = player(test, "ControlAttacker", "zh_cn");
        var victim = player(test, "ControlVictim", "en_us");
        var connection = (CaptureConnection) attacker.connection;
        CarpetLanguage.setPreference(attacker, CarpetLanguage.byCode("en_us"));

        try {
            run(test, "carpet PVPcontrol ops");
            server.getPlayerList().op(attacker.getGameProfile());
            for (int i = 0; i < 4; i++) {
                test.assertTrue(!attack(attacker, victim), "An operator was restricted in ops mode");
            }
            test.assertTrue(connection.warning == null && connection.disconnected == null, "Operator received punishment in ops mode");

            run(test, "carpet PVPcontrol true");
            victim.gameMode.changeGameModeForPlayer(GameType.ADVENTURE);
            for (int i = 0; i < 4; i++) {
                test.assertTrue(!attack(attacker, victim), "An adventure-mode target counted toward the warning");
            }
            victim.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            var fake = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "PvpFixtureFake"));
            for (int i = 0; i < 4; i++) {
                test.assertTrue(!attack(attacker, fake), "A NeoForge fake target counted toward the warning");
            }
            test.assertTrue(connection.warning == null, "An ineligible target caused a warning");

            test.assertTrue(!attack(attacker, victim) && !attack(attacker, victim) && connection.warning == null,
                    "PvP warning appeared before the third attack");
            test.assertTrue(!attack(attacker, victim) && connection.warning != null
                    && connection.warning.getString().startsWith("禁止 PvP"), "Third attack lacked the client-language action bar warning");
            test.assertTrue(connection.disconnected == null && attack(attacker, victim) && connection.disconnected != null,
                    "Continued attacking did not cancel and kick on the fourth attack");

            run(test, "carpet PVPcontrol false");
            test.assertTrue(!attack(attacker, victim), "Disabled PvP control still canceled attacks");

            run(test, "carpet PVPcontrol true");
            connection.warning = null;
            connection.disconnected = null;
            var arrow = new Arrow(test.getLevel(), attacker, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            var damage = test.getLevel().damageSources().arrow(arrow, attacker);
            for (int i = 0; i < 3; i++) {
                NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(victim, new DamageContainer(damage, 2)));
            }
            test.assertTrue(connection.warning == null, "One projectile was counted multiple times");
            test.assertTrue(!attack(attacker, victim) && !attack(attacker, victim) && connection.warning != null,
                    "The first projectile hit did not count as one attack");
            verifyRollingWindow(test);
        } finally {
            server.getPlayerList().deop(attacker.getGameProfile());
            run(test, "carpet PVPcontrol false");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "pvp_properties")
    public static void persistsDedicatedPvpAndRestoresOriginalValue(GameTestHelper test) throws Exception {
        var directory = Files.createTempDirectory("carpet-pvp-test-");
        var source = directory.resolve("server.properties");
        try {
            Files.writeString(source, "pvp=true\nmotd=PvP fixture\n");
            var settings = new DedicatedServerSettings(source);
            test.assertTrue(changeDedicated(settings, true) && !settings.getProperties().pvp
                    && !DedicatedServerProperties.fromFile(source).pvp, "Disabling did not update runtime settings and disk");
            test.assertTrue(Files.readString(source).contains("motd=PvP fixture"), "Saving PvP discarded another server property");
            var restarted = new DedicatedServerSettings(source);
            test.assertTrue(!changeDedicated(restarted, true) && !restarted.getProperties().pvp,
                    "Reapplying disablePVP after startup changed the baseline");
            test.assertTrue(changeDedicated(restarted, false) && restarted.getProperties().pvp
                    && DedicatedServerProperties.fromFile(source).pvp, "Re-enabling after restart did not restore pvp=true");

            Files.writeString(source, "pvp=false\nmotd=PvP fixture\n");
            var originallyDisabled = new DedicatedServerSettings(source);
            test.assertTrue(!changeDedicated(originallyDisabled, true) && !changeDedicated(originallyDisabled, false)
                    && !DedicatedServerProperties.fromFile(source).pvp, "Restoring enabled PvP against the original server setting");
        } finally {
            Files.deleteIfExists(source);
            Files.deleteIfExists(directory);
        }
        test.succeed();
    }

    private static boolean changeDedicated(DedicatedServerSettings settings, boolean disabled) throws Exception {
        var update = Class.forName("neoforge_carpet.rules.pvp.DedicatedPvpSettings")
                .getDeclaredMethod("update", DedicatedServerSettings.class, boolean.class);
        update.setAccessible(true);
        try {
            return (boolean) update.invoke(null, settings, disabled);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }

    private static void verifyRollingWindow(GameTestHelper test) throws ReflectiveOperationException {
        Class<?> type = Class.forName("neoforge_carpet.rules.pvp.PvpRules$AttackWindow");
        var constructor = type.getDeclaredConstructor();
        var record = type.getDeclaredMethod("record", long.class);
        constructor.setAccessible(true);
        record.setAccessible(true);
        Object window = constructor.newInstance();
        long second = TimeUnit.SECONDS.toNanos(1);
        test.assertTrue(record.invoke(window, 0L).toString().equals("ALLOW")
                && record.invoke(window, second).toString().equals("ALLOW")
                && record.invoke(window, 5 * second).toString().equals("ALLOW")
                && record.invoke(window, 5 * second + 1).toString().equals("WARN")
                && record.invoke(window, 11 * second).toString().equals("ALLOW"), "Incorrect rolling window or warning expiry");
    }

    private static boolean attack(ServerPlayer attacker, ServerPlayer victim) {
        return NeoForge.EVENT_BUS.post(new AttackEntityEvent(attacker, victim)).isCanceled();
    }

    private static void disableCriticalDamageBonus(LivingEntity attacker) {
        // Apothic Attributes can roll a critical hit for both player and mob damage sources.
        BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("apothic_attributes", "crit_damage"))
                .map(attacker::getAttribute)
                .ifPresent(attribute -> attribute.setBaseValue(1.0));
    }

    private static void resetHealth(ServerPlayer victim, float absorption) {
        victim.invulnerableTime = 0;
        victim.setHealth(250);
        victim.setAbsorptionAmount(absorption);
    }

    private static ServerPlayer player(GameTestHelper test, String name, String language) throws ReflectiveOperationException {
        var level = test.getLevel();
        ClientInformation defaults = ClientInformation.createDefault();
        ClientInformation options = new ClientInformation(language, defaults.viewDistance(), defaults.chatVisibility(),
                defaults.chatColors(), defaults.modelCustomisation(), defaults.mainHand(), defaults.textFilteringEnabled(),
                defaults.allowsListing());
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name), options);
        player.connection = new CaptureConnection(player);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var immunity = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
        immunity.setAccessible(true);
        immunity.setInt(player, 0);
        return player;
    }

    private static void run(GameTestHelper test, String command) {
        var server = test.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static final class CaptureConnection extends ServerGamePacketListenerImpl {
        private Component warning;
        private Component disconnected;

        CaptureConnection(ServerPlayer player) {
            super(player.server, connection(), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        private static Connection connection() {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(new EmbeddedChannel());
            return connection;
        }

        @Override
        public void send(Packet<?> packet) {
            send(packet, null);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundSystemChatPacket message && message.overlay()) {
                warning = message.content();
            }
        }

        @Override
        public void disconnect(Component reason) {
            disconnected = reason;
        }
    }
}
