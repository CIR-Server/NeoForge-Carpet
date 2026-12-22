package neoforge_carpet.network;

import io.netty.util.AttributeKey;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.apache.maven.artifact.versioning.ComparableVersion;

import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** The session follows the network connection across respawns, never the UUID across reconnects. */
public final class ClientVersionTracker {
    public static final String MIN_CLIENT_VERSION = "1.1.0";
    private static final AttributeKey<Session> SESSION = AttributeKey.valueOf("neoforge_carpet:handshake");
    private static final int TIMEOUT = 200;
    private static final long NOTICE_DELAY = TimeUnit.SECONDS.toNanos(5);
    // Reject ambiguous development labels. The release suffix matters even when the three numbers match.
    private static final Pattern RELEASE = Pattern.compile(
            "(\\d+\\.\\d+\\.\\d+(?:-?(?:alpha|beta|rc|fix)(?:[.-]?\\d+)?)?)(?:\\+[0-9a-z.-]+)?",
            Pattern.CASE_INSENSITIVE);

    public enum Status {
        NO_CHANNEL, WAITING, TIMED_OUT, TOO_OLD, LEGACY_CHANNELS, COMPATIBLE;

        public boolean compatible() {
            return this == COMPATIBLE || this == LEGACY_CHANNELS;
        }
    }

    private static final class Session {
        final long joinedAt = System.nanoTime();
        boolean upgradePending;
        int age;
        String version;
        Set<String> mods = Set.of();
        Status status = Status.WAITING;
    }

    private ClientVersionTracker() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ClientVersionTracker::onLogin);
        NeoForge.EVENT_BUS.addListener(ClientVersionTracker::onTick);
        NeoForge.EVENT_BUS.addListener(ClientVersionTracker::onLogout);
    }

    private static Session session(ServerPlayer player) {
        if (player.connection == null) return null;
        var channel = player.connection.getConnection().channel();
        return channel == null || !channel.hasAttr(SESSION) ? null : channel.attr(SESSION).get();
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof CarpetPlayer || player.isFakePlayer()) {
            return;
        }
        if (!player.connection.hasChannel(ClientVersionPayload.TYPE)) {
            NeoForgeCarpet.LOGGER.info("[Carpet] {} joined without a client version channel", player.getGameProfile().getName());
            return;
        }
        var session = new Session();
        player.connection.getConnection().channel().attr(SESSION).set(session);
        // Only 1.1.0+ peers advertise client_version. Older senders cannot answer a new Hi.
        // Their negotiated capabilities are usable even if the one-shot version report is lost.
        if (!player.connection.hasChannel(ServerHiPayload.TYPE) && player.connection.hasChannel(ClientRulesPayload.TYPE)) {
            session.status = Status.LEGACY_CHANNELS;
        } else {
            requestVersion(player);
        }
    }

    private static void requestVersion(ServerPlayer player) {
        if (player.connection.hasChannel(ServerHiPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new ServerHiPayload(ClientVersionPayload.localVersion()));
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Session session = session(player);
        if (session == null) return;
        if (session.upgradePending && System.nanoTime() - session.joinedAt >= NOTICE_DELAY) {
            session.upgradePending = false;
            player.sendSystemMessage(CarpetLanguage.forPlayer(player)
                    .text("login.client_upgrade", ClientVersionPayload.localVersion()).withStyle(ChatFormatting.YELLOW));
        }
        if (session.status != Status.WAITING) return;
        int age = ++session.age;
        if (age == 40 || age == 100) {
            requestVersion(player);
        } else if (age == TIMEOUT) {
            session.status = Status.TIMED_OUT;
            NeoForgeCarpet.LOGGER.info("[Carpet] {} negotiated the version channel but has not replied after {} ticks",
                    player.getGameProfile().getName(), TIMEOUT);
        }
    }

    public static void record(ServerPlayer player, String version, String mods) {
        Session session = session(player);
        if (session == null || session.version != null || version == null || version.length() > 128
                || !version.strip().matches("[0-9][a-zA-Z0-9._+-]*")) {
            return;
        }
        session.version = version.strip();
        session.mods = mods == null || mods.isBlank() ? Set.of() : Set.copyOf(Arrays.asList(mods.split(",")));
        session.status = atLeast(session.version, MIN_CLIENT_VERSION) ? Status.COMPATIBLE : Status.TOO_OLD;
        // Negotiating a legacy channel or timing out never proves that a particular version is installed.
        session.upgradePending = session.status == Status.COMPATIBLE
                && needsUpgrade(session.version, ClientVersionPayload.localVersion());
        NeoForgeCarpet.LOGGER.info("[Carpet] {} reported client {}, server {}, status {}",
                player.getGameProfile().getName(), session.version, ClientVersionPayload.localVersion(), session.status);
        if (session.status == Status.COMPATIBLE && player.connection.hasChannel(ServerHiPayload.TYPE)) {
            ClientRuleSync.send(player);
        }
    }

    private static boolean needsUpgrade(String client, String server) {
        var reported = RELEASE.matcher(client);
        var local = RELEASE.matcher(server);
        if (!reported.matches() || !local.matches()) return false;
        var installed = new ComparableVersion(reported.group(1));
        return installed.compareTo(new ComparableVersion(MIN_CLIENT_VERSION)) > 0
                && installed.compareTo(new ComparableVersion(local.group(1))) < 0;
    }

    public static Status status(ServerPlayer player) {
        Session session = session(player);
        return session == null ? Status.NO_CHANNEL : session.status;
    }

    public static String failureKey(ServerPlayer player) {
        return switch (status(player)) {
            case NO_CHANNEL -> "rules.client_carpet_missing";
            case WAITING -> "rules.client_carpet_waiting";
            case TIMED_OUT -> "rules.client_carpet_timeout";
            case TOO_OLD -> "rules.client_carpet_too_old";
            case COMPATIBLE, LEGACY_CHANNELS -> throw new IllegalStateException("Compatible client has no handshake failure");
        };
    }

    public static boolean compatible(ServerPlayer player) {
        return status(player).compatible();
    }

    public static boolean hasMod(ServerPlayer player, String modId) {
        Session session = session(player);
        return session != null && session.mods.contains(modId);
    }

    public static String version(ServerPlayer player) {
        Session session = session(player);
        return session == null ? null : session.version;
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && session(player) != null) {
            player.connection.getConnection().channel().attr(SESSION).set(null);
        }
    }

    static boolean atLeast(String version, String minimum) {
        int[] actual = numbers(version);
        int[] required = numbers(minimum);
        for (int i = 0; i < 3; i++) {
            if (actual[i] != required[i]) {
                return actual[i] > required[i];
            }
        }
        return true;
    }

    private static int[] numbers(String version) {
        String base = version == null ? "" : version.strip().split("-", 2)[0];
        base = base.replaceAll("[^0-9.].*$", "");
        String[] parts = base.split("\\.");
        int[] result = new int[3];
        for (int i = 0; i < 3 && i < parts.length; i++) {
            try {
                result[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException ignored) {
                result[i] = 0;
            }
        }
        return result;
    }
}
