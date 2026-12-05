package neoforge_carpet.metrics;

import neoforge_carpet.compat.CirStorageSyncStats;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.lifetime.LifetimePresentation;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Subscription registry for every Carpet logger plus the Tab footer delivery that the
 * TPS/mobcaps/counter/packets loggers use.
 *
 * <p>Ported from Carpet: NeoForged 1.0.8's {@code LoggerRegistry}/{@code Logger}/
 * {@code HUDController} (MIT); behaviour matches Fabric Carpet 1.4.147. Subscriptions
 * survive a disconnect: {@link #remove(ServerPlayer)} keeps the state in an offline map
 * and {@link #restore(ServerPlayer)} moves it back, mirroring upstream's
 * {@code subscribedOfflinePlayers}. {@link #clear()} drops both maps when the server
 * stops.</p>
 */
public final class MetricsHud {
    private static final List<DyeColor> DEFAULT_COUNTER_COLORS = List.of(DyeColor.WHITE);
    private static final Map<UUID, Subscription> SUBSCRIPTIONS = new HashMap<>();
    private static final Map<UUID, Subscription> OFFLINE_SUBSCRIPTIONS = new HashMap<>();
    private static final EnumSet<Kind> ACTIVE = EnumSet.noneOf(Kind.class);
    private static final Map<String, Component> SCRIPT_HEADERS = new HashMap<>();
    private static final Map<String, Component> SCRIPT_FOOTERS = new HashMap<>();
    private static MinecraftServer server;

    private MetricsHud() {
    }

    /**
     * Upstream loggers and the additional NeoForge Carpet diagnostics.
     */
    public enum Kind {
        TPS("tps", "", new String[0]),
        SERVER_LOAD("serverLoad", "", new String[0]),
        PACKETS("packets", "", new String[0]),
        CIR_STORAGE_SYNC("cirStorageSync", "", new String[0]),
        LIFETIME("lifetime", "", new String[0]),
        MOBCAPS("mobcaps", "dynamic", new String[]{"dynamic", "overworld", "nether", "end"}),
        CARPET_LEGACY_MOBCAPS("carpetLegacyMobcaps", "dynamic",
                new String[]{"dynamic", "overworld", "nether", "end"}),
        COUNTER("counter", "white",
                Arrays.stream(DyeColor.values()).map(DyeColor::getName).toArray(String[]::new)),
        TNT("tnt", "brief", new String[]{"brief", "full"}),
        EXPLOSIONS("explosions", "brief", new String[]{"brief", "full"}),
        FALLING_BLOCKS("fallingBlocks", "brief", new String[]{"brief", "full"}),
        PROJECTILES("projectiles", "brief", new String[]{"brief", "full"}),
        PATHFINDING("pathfinding", "20", new String[]{"2", "5", "10", "20"});

        private final String commandName;
        private final String defaultOption;
        private final String[] options;

        Kind(String commandName, String defaultOption, String[] options) {
            this.commandName = commandName;
            this.defaultOption = defaultOption;
            this.options = options;
        }

        public String commandName() {
            return commandName;
        }

        public String defaultOption() {
            return defaultOption;
        }

        public String[] options() {
            return options;
        }

        public boolean hasOptions() {
            return options.length > 0;
        }

        /** True for loggers delivered through the Tab footer instead of chat. */
        public boolean isHud() {
            return this == TPS || this == SERVER_LOAD || this == PACKETS || this == CIR_STORAGE_SYNC || this == MOBCAPS
                    || this == CARPET_LEGACY_MOBCAPS || this == COUNTER || this == LIFETIME;
        }
    }

    private static final List<Kind> SORTED_KINDS = Arrays.stream(Kind.values())
            .sorted(Comparator.comparing(Kind::commandName))
            .toList();

    private static final class Subscription {
        private final EnumMap<Kind, String> options = new EnumMap<>(Kind.class);

        private String option(Kind kind) {
            return options.get(kind);
        }

        private boolean has(Kind kind) {
            return options.containsKey(kind);
        }

        private void put(Kind kind, String option) {
            // Only one mobcap style per player, exactly like the previous implementation.
            if (kind == Kind.MOBCAPS) {
                options.remove(Kind.CARPET_LEGACY_MOBCAPS);
            } else if (kind == Kind.CARPET_LEGACY_MOBCAPS) {
                options.remove(Kind.MOBCAPS);
            }
            options.put(kind, option);
        }

        private void remove(Kind kind) {
            options.remove(kind);
        }

        private boolean isEmpty() {
            return options.isEmpty();
        }

        private boolean hasHud() {
            return options.keySet().stream().anyMatch(Kind::isHud);
        }
    }

    public static List<Kind> kinds() {
        return SORTED_KINDS;
    }

    public static Kind kindByName(String name) {
        if (name == null) {
            return null;
        }
        for (Kind kind : Kind.values()) {
            if (kind.commandName.equalsIgnoreCase(name)) {
                return kind;
            }
        }
        return null;
    }

    /** Called once the server is running so chat loggers can resolve online players. */
    public static void serverStarted(MinecraftServer minecraftServer) {
        server = minecraftServer;
    }

    /** O(1) isNeeded check used by the packet counter and entity loggers. */
    public static boolean isActive(Kind kind) {
        return ACTIVE.contains(kind);
    }

    public static boolean hasOption(Kind kind, String option) {
        for (Subscription subscription : SUBSCRIPTIONS.values()) {
            if (option.equals(subscription.option(kind))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSubscribed(ServerPlayer player, Kind kind) {
        Subscription subscription = SUBSCRIPTIONS.get(player.getUUID());
        return subscription != null && subscription.has(kind);
    }

    /** Returns the subscribed option, null when not subscribed, "" for option-less loggers. */
    public static String subscriptionOption(ServerPlayer player, Kind kind) {
        Subscription subscription = SUBSCRIPTIONS.get(player.getUUID());
        return subscription == null ? null : subscription.option(kind);
    }

    /** Subscribes the player. Replaces an existing option and the other mobcap style. */
    public static void subscribe(ServerPlayer player, Kind kind, String option) {
        String chosen = option == null || option.isEmpty() ? kind.defaultOption() : option;
        Subscription subscription = SUBSCRIPTIONS.computeIfAbsent(player.getUUID(), ignored -> new Subscription());
        subscription.put(kind, chosen);
        recomputeActive();
        if (kind.isHud()) {
            refresh(player);
        }
    }

    /** Unsubscribes the player from one logger. */
    public static void unsubscribe(ServerPlayer player, Kind kind) {
        Subscription subscription = SUBSCRIPTIONS.get(player.getUUID());
        if (subscription == null || !subscription.has(kind)) {
            return;
        }
        boolean wasHud = kind.isHud();
        subscription.remove(kind);
        boolean empty = subscription.isEmpty();
        if (empty) {
            SUBSCRIPTIONS.remove(player.getUUID());
        }
        recomputeActive();
        if (wasHud) {
            if (empty) {
                send(player, Component.empty());
            } else {
                refresh(player);
            }
        }
    }

    /** Subscribes or unsubscribes; returns true when the player ended up subscribed. */
    public static boolean toggle(ServerPlayer player, Kind kind) {
        if (isSubscribed(player, kind)) {
            unsubscribe(player, kind);
            return false;
        }
        subscribe(player, kind, kind.defaultOption());
        return true;
    }

    /** Removes every subscription of the player, including the reconnect snapshot. */
    public static void clearPlayer(ServerPlayer player) {
        Subscription subscription = SUBSCRIPTIONS.remove(player.getUUID());
        OFFLINE_SUBSCRIPTIONS.remove(player.getUUID());
        if (subscription != null && subscription.hasHud()) {
            send(player, Component.empty());
        }
        recomputeActive();
    }

    /**
     * Delivers one chat logger message set. The message array is built once per option,
     * shared by every subscribed player, exactly like Carpet's {@code Logger.log}.
     */
    public static void log(Kind kind, Function<String, Component[]> messageProvider) {
        if (!ACTIVE.contains(kind) || SUBSCRIPTIONS.isEmpty()) {
            return;
        }
        MinecraftServer current = server;
        if (current == null) {
            return;
        }
        Map<String, Component[]> canned = new HashMap<>();
        for (Map.Entry<UUID, Subscription> entry : SUBSCRIPTIONS.entrySet()) {
            String option = entry.getValue().option(kind);
            if (option == null) {
                continue;
            }
            ServerPlayer player = current.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            Component[] messages = canned.get(option);
            if (messages == null && !canned.containsKey(option)) {
                messages = messageProvider.apply(option);
                canned.put(option, messages);
            }
            if (messages == null) {
                continue;
            }
            for (Component message : messages) {
                player.sendSystemMessage(message);
            }
        }
    }

    /**
     * Moves a disconnected player's subscription into the offline map so a reconnect can
     * restore it. Called from the logout listener in {@code NeoForgeCarpet}.
     */
    public static void remove(ServerPlayer player) {
        Subscription subscription = SUBSCRIPTIONS.remove(player.getUUID());
        if (subscription != null && !subscription.isEmpty()) {
            OFFLINE_SUBSCRIPTIONS.put(player.getUUID(), subscription);
        }
        SCRIPT_HEADERS.remove(player.getGameProfile().getName());
        SCRIPT_FOOTERS.remove(player.getGameProfile().getName());
        recomputeActive();
    }

    /** Restores a reconnect snapshot; returns false when the player had nothing saved. */
    public static boolean restore(ServerPlayer player) {
        Subscription subscription = OFFLINE_SUBSCRIPTIONS.remove(player.getUUID());
        if (subscription == null || subscription.isEmpty()) {
            return false;
        }
        SUBSCRIPTIONS.put(player.getUUID(), subscription);
        recomputeActive();
        if (subscription.hasHud()) {
            refresh(player);
        }
        return true;
    }

    public static void refresh(ServerPlayer player) {
        Subscription subscription = SUBSCRIPTIONS.get(player.getUUID());
        if (subscription != null) {
            publish(player, subscription, new Samples(player.serverLevel().getServer()));
        }
    }

    public static void refreshScriptHud(ServerPlayer player) {
        Subscription subscription = SUBSCRIPTIONS.get(player.getUUID());
        if (subscription == null) {
            send(player, Component.empty());
        } else {
            refresh(player);
        }
    }

    private static void publish(ServerPlayer player, Subscription subscription, Samples samples) {
        CarpetLanguage language = CarpetLanguage.forPlayer(player);
        MutableComponent footer = Component.empty();
        if (subscription.has(Kind.TPS)) {
            appendLine(footer, samples.tps());
        }
        if (subscription.has(Kind.SERVER_LOAD)) {
            appendLine(footer, samples.serverLoad(language));
        }
        String option = subscription.option(Kind.MOBCAPS);
        if (option != null) {
            appendLine(footer, samples.mobcaps(levelFor(player, option), false, language));
        }
        option = subscription.option(Kind.CARPET_LEGACY_MOBCAPS);
        if (option != null) {
            appendLine(footer, samples.mobcaps(levelFor(player, option), true, language));
        }
        option = subscription.option(Kind.COUNTER);
        if (option != null) {
            for (DyeColor color : parseColors(option)) {
                appendLine(footer, samples.counter(color, language));
            }
        }
        if (subscription.has(Kind.PACKETS)) {
            appendLine(footer, samples.packets());
        }
        if (subscription.has(Kind.CIR_STORAGE_SYNC)) {
            appendLine(footer, samples.cirStorageSync(language));
        }
        if (subscription.has(Kind.LIFETIME)
                && CarpetSettings.allows(player.createCommandSourceStack(), CarpetSettings.commandLifeTime)) {
            appendLine(footer, samples.lifetime(player.serverLevel(), language));
        }
        send(player, footer);
    }

    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer current = event.getServer();
        if (current == null) {
            return;
        }
        if (server != current) {
            server = current;
        }
        if (SUBSCRIPTIONS.isEmpty() || current.getTickCount() % 20 != 0) {
            return;
        }

        Samples samples = new Samples(current);
        var iterator = SUBSCRIPTIONS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            ServerPlayer player = current.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                // Missed logout event (e.g. crash): keep the snapshot for a reconnect.
                iterator.remove();
                OFFLINE_SUBSCRIPTIONS.put(entry.getKey(), entry.getValue());
                continue;
            }
            if (entry.getValue().hasHud()) {
                publish(player, entry.getValue(), samples);
            }
        }
        recomputeActive();
        if (ACTIVE.contains(Kind.PACKETS)) {
            PacketCounter.reset();
        }
    }

    private static void recomputeActive() {
        ACTIVE.clear();
        for (Subscription subscription : SUBSCRIPTIONS.values()) {
            ACTIVE.addAll(subscription.options.keySet());
        }
        if (!ACTIVE.contains(Kind.PACKETS)) {
            PacketCounter.reset();
        }
    }

    private static ServerLevel levelFor(ServerPlayer player, String option) {
        MinecraftServer current = player.getServer();
        return switch (option.toLowerCase(Locale.ROOT)) {
            case "overworld" -> current == null ? null : current.getLevel(Level.OVERWORLD);
            case "nether" -> current == null ? null : current.getLevel(Level.NETHER);
            case "end" -> current == null ? null : current.getLevel(Level.END);
            default -> player.serverLevel();
        };
    }

    private static List<DyeColor> parseColors(String option) {
        List<DyeColor> colors = new ArrayList<>();
        for (String name : option.split(",")) {
            DyeColor color = DyeColor.byName(name.strip().toLowerCase(Locale.ROOT), null);
            if (color != null && !colors.contains(color)) {
                colors.add(color);
            }
        }
        return colors.isEmpty() ? DEFAULT_COUNTER_COLORS : colors;
    }

    private static void appendLine(MutableComponent footer, Component line) {
        if (!footer.getSiblings().isEmpty()) {
            footer.append("\n");
        }
        footer.append(line);
    }

    private static void send(ServerPlayer player, Component footer) {
        String name = player.getGameProfile().getName();
        Component scriptFooter = SCRIPT_FOOTERS.get(name);
        if (scriptFooter != null && !scriptFooter.getString().isEmpty()) {
            footer = footer.getString().isEmpty()
                    ? scriptFooter : footer.copy().append("\n").append(scriptFooter);
        }
        player.connection.send(new ClientboundTabListPacket(SCRIPT_HEADERS.getOrDefault(name, Component.empty()), footer));
    }

    public static Map<String, Component> scriptHeaders() {
        return SCRIPT_HEADERS;
    }

    public static Map<String, Component> scriptFooters() {
        return SCRIPT_FOOTERS;
    }

    private static final class Samples {
        private final MinecraftServer server;
        private final Map<CarpetLanguage, Map<ResourceKey<Level>, Component>> mobcaps = new HashMap<>();
        private final Map<ResourceKey<Level>, Component> legacyMobcaps = new HashMap<>();
        private final Map<CarpetLanguage, Map<ResourceKey<Level>, Component>> lifetimes = new HashMap<>();
        private final Map<CarpetLanguage, Map<DyeColor, Component>> counters = new HashMap<>();
        private final Map<CarpetLanguage, Component> loadLines = new HashMap<>();
        private final Map<CarpetLanguage, Component> cirStorageSyncLines = new HashMap<>();
        private Component tps;
        private Component packets;
        private ServerMetrics.LoadSample load;
        private CirStorageSyncStats cirStorageSync;

        private Samples(MinecraftServer server) {
            this.server = server;
        }

        private Component tps() {
            if (tps == null) {
                tps = ServerMetrics.tps(server);
            }
            return tps;
        }

        private Component serverLoad(CarpetLanguage language) {
            if (load == null) {
                load = ServerMetrics.LoadSample.read();
            }
            return loadLines.computeIfAbsent(language, load::format);
        }

        private Component packets() {
            if (packets == null) {
                packets = Component.literal("I/" + PacketCounter.totalIn + " O/" + PacketCounter.totalOut)
                        .withStyle(ChatFormatting.WHITE);
            }
            return packets;
        }

        private Component cirStorageSync(CarpetLanguage language) {
            if (cirStorageSync == null) {
                cirStorageSync = CirStorageSyncStats.read();
            }
            return cirStorageSyncLines.computeIfAbsent(language, cirStorageSync::format);
        }

        private Component mobcaps(ServerLevel level, boolean legacy, CarpetLanguage language) {
            if (level == null) {
                return ServerMetrics.compactMobcaps(null, legacy, language);
            }
            Map<ResourceKey<Level>, Component> cache = legacy ? legacyMobcaps
                    : mobcaps.computeIfAbsent(language, ignored -> new HashMap<>());
            return cache.computeIfAbsent(level.dimension(), ignored -> ServerMetrics.compactMobcaps(level, legacy, language));
        }

        private Component lifetime(ServerLevel level, CarpetLanguage language) {
            return lifetimes.computeIfAbsent(language, ignored -> new HashMap<>())
                    .computeIfAbsent(level.dimension(), ignored -> LifetimePresentation.tabFooter(level, language));
        }

        private Component counter(DyeColor color, CarpetLanguage language) {
            return counters.computeIfAbsent(language, ignored -> new EnumMap<>(DyeColor.class))
                    .computeIfAbsent(color, key -> HopperCounter.getCounter(key).formatBrief(server, language));
        }
    }

    /** Drops every subscription, reconnect snapshot and script footer when the server stops. */
    public static void clear() {
        SUBSCRIPTIONS.clear();
        OFFLINE_SUBSCRIPTIONS.clear();
        ACTIVE.clear();
        SCRIPT_HEADERS.clear();
        SCRIPT_FOOTERS.clear();
        server = null;
    }
}
