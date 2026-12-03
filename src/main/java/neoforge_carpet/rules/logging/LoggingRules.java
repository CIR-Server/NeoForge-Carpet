package neoforge_carpet.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Logger registry bootstrapping, {@code defaultLoggers} auto-subscription and the
 * reconnect snapshot restore.
 *
 * <p>Upstream reference: Carpet: NeoForged 1.0.8 {@code LoggerRegistry.playerConnected}
 * and {@code Logger.onPlayerConnect}; the offline map itself lives in
 * {@link MetricsHud} so {@code NeoForgeCarpet}'s existing logout hook can feed it.</p>
 */
public final class LoggingRules {
    /** Players seen since this server start; upstream's {@code LoggerRegistry.seenPlayers}. */
    private static final Set<UUID> SEEN_PLAYERS = new HashSet<>();
    private static boolean initialized;

    private LoggingRules() {
    }

    public static void register(IEventBus bus) {
        if (initialized) {
            return;
        }
        initialized = true;
        NeoForge.EVENT_BUS.addListener(TNTLogHelper::onEntityJoined);
        // Game bus: restore (or apply defaultLoggers on first join) when a player connects.
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                onPlayerJoined(player);
            }
        });
    }

    private static void onPlayerJoined(ServerPlayer player) {
        boolean firstTime = SEEN_PLAYERS.add(player.getUUID());
        boolean restored = MetricsHud.restore(player);
        if (!restored && firstTime) {
            applyDefaultLoggers(player);
        }
    }

    /**
     * Reads {@code defaultLoggers}: comma separated entries, each either {@code <logger>}
     * or {@code <logger> <option>}; {@code none} disables auto-subscription.
     */
    private static void applyDefaultLoggers(ServerPlayer player) {
        String configured = CarpetSettings.defaultLoggers.value();
        if (configured == null || configured.isBlank()) {
            return;
        }
        for (String entry : configured.split(",")) {
            String trimmed = entry.strip();
            if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("none")) {
                continue;
            }
            String[] parts = trimmed.split("\\s+", 2);
            Kind kind = MetricsHud.kindByName(parts[0]);
            if (kind == null) {
                continue;
            }
            String option = parts.length > 1 ? parts[1].strip() : kind.defaultOption();
            if (!isValidOption(kind, option)) {
                continue;
            }
            MetricsHud.subscribe(player, kind, option);
        }
    }

    private static boolean isValidOption(Kind kind, String option) {
        if (kind == Kind.COUNTER) {
            return !parseColors(option).isEmpty();
        }
        if (!kind.hasOptions()) {
            return option.isEmpty();
        }
        for (String valid : kind.options()) {
            if (valid.equalsIgnoreCase(option)) {
                return true;
            }
        }
        return false;
    }

    private static List<DyeColor> parseColors(String option) {
        List<DyeColor> colors = new ArrayList<>();
        for (String name : option.split(",")) {
            DyeColor color = DyeColor.byName(name.strip().toLowerCase(Locale.ROOT), null);
            if (color != null && !colors.contains(color)) {
                colors.add(color);
            }
        }
        return colors;
    }

    public static void applyStartup(MinecraftServer server) {
        MetricsHud.serverStarted(server);
    }

    public static void clear() {
        SEEN_PLAYERS.clear();
        ExplosionLogHelper.clear();
        // Also drop subscriptions here so a stopped server never keeps logger state even if
        // the call order around RuleHooks.clear() changes.
        MetricsHud.clear();
    }
}
