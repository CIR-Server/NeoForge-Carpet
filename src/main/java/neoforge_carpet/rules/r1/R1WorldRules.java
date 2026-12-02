package neoforge_carpet.rules.r1;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.TimeUtil;
import net.minecraft.world.level.border.BorderStatus;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.bus.api.IEventBus;

/**
 * R1 world rules: chain stickiness, creative chunk loading, interaction update suppression,
 * tick-synced world borders, barrier update suppression and thick nether fungi.
 *
 * <p>All behaviour lives in {@code neoforge_carpet.mixin.rules.r1.worldA} and reads the rule
 * value on every call, so changing a rule takes effect immediately. The exception is
 * {@code tickSyncedWorldBorders}: upstream handles an in-flight border lerp in its Fabric
 * {@code WorldBorderValidator} and re-issues the lerp so it switches between wall-clock and
 * game-tick timing. There is no validator in this port, so the same re-issue runs from the
 * rule's {@code onChange} and from {@link #applyStartup(MinecraftServer)} over every
 * {@link ServerLevel}'s {@link WorldBorder}.</p>
 */
public final class R1WorldRules {
    private static MinecraftServer server;

    private R1WorldRules() {
    }

    public static void register(IEventBus bus) {
        CarpetSettings.tickSyncedWorldBorders.onChange(value -> reapplyWorldBorders());
    }

    public static void applyStartup(MinecraftServer server) {
        R1WorldRules.server = server;
        reapplyWorldBorders();
    }

    public static void clear() {
        server = null;
    }

    /** Server reference used by the tick-synced border mixin; {@code null} while stopped. */
    public static MinecraftServer server() {
        return server;
    }

    /**
     * Current average wall-clock milliseconds per server tick.
     *
     * <p>Mirrors the estimate upstream's {@code TickSyncedBorderExtent#getLerpRemainingTime}
     * uses: the tick-rate manager's configured tick duration, or the measured average tick time
     * when that is slower (sprinting keeps the configured value). Clients still lerp in real
     * time, so the remaining time reported to them has to be converted from ticks.</p>
     */
    public static double millisecondsPerTick() {
        MinecraftServer current = server;
        if (current == null) {
            return 50.0D;
        }
        double ms = current.getAverageTickTimeNanos() / (double) TimeUtil.NANOSECONDS_PER_MILLISECOND;
        if (!current.tickRateManager().isSprinting()) {
            ms = Math.max(ms, current.tickRateManager().millisecondsPerTick());
        }
        return ms > 0.0D ? ms : 50.0D;
    }

    /**
     * Re-issues every moving world border so the new timing mode applies to the rest of the
     * current lerp. This is a port of upstream's {@code WorldBorderValidator#validate} body.
     */
    private static void reapplyWorldBorders() {
        MinecraftServer current = server;
        if (current == null) {
            return;
        }
        for (ServerLevel level : current.getAllLevels()) {
            WorldBorder border = level.getWorldBorder();
            if (border.getStatus() == BorderStatus.STATIONARY) {
                continue;
            }
            double from = border.getSize();
            double to = border.getLerpTarget();
            long remaining = border.getLerpRemainingTime();
            border.lerpSizeBetween(from, to, remaining);
        }
    }
}
