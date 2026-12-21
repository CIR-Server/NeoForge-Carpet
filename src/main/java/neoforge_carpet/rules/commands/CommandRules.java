// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.rules.commands;

import neoforge_carpet.command.InfoCommands;
import neoforge_carpet.command.SpawnCommands;
import neoforge_carpet.command.TestCarpetCommand;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Wires the query commands introduced by this area.
 *
 * <p>Commands are registered from a {@link RegisterCommandsEvent} listener added here
 * instead of {@code CarpetCommands}, so the command surface of this area stays inside
 * its own files. Rule permissions are evaluated live by each command's
 * {@code requires} predicate, so toggling {@code commandSpawn}/{@code commandInfo} at
 * runtime takes effect without touching the dispatcher.</p>
 */
public final class CommandRules {
    /**
     * Integration point for the tracking implementation owned by Codex: a black carpet
     * normally prints mobcaps; when a hook is installed it may take over first (for
     * example to print a tracking report while tracking is running). Returning
     * {@code true} means the hook handled the action and no mobcaps are printed.
     */
    @FunctionalInterface
    public interface TrackingHook {
        boolean handle(ServerPlayer player, ServerLevel level, BlockPos pos);
    }

    private static volatile TrackingHook trackingHook;

    private CommandRules() {
    }

    public static void register(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(CommandRules::registerCommands);
        PerimeterSpawning.register(NeoForge.EVENT_BUS);
        setTrackingHook((player, level, pos) -> {
            if (!SpawnTracking.isActive(level.getServer())) {
                return false;
            }
            SpawnTracking.report(level.getServer(), CarpetLanguage.forPlayer(player)).forEach(player::sendSystemMessage);
            return true;
        });
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        SpawnCommands.register(event.getDispatcher());
        InfoCommands.register(event.getDispatcher());
        TestCarpetCommand.register(event.getDispatcher());
    }

    public static void applyStartup(MinecraftServer server) {
    }

    public static void clear() {
        SpawnTracking.clear();
        SpawnControls.clear();
        PerimeterSpawning.resetAll();
        FastTravelSpawning.clear();
    }

    /** Installs the black-carpet tracking hook. Pass {@code null} to remove it. */
    public static void setTrackingHook(TrackingHook hook) {
        trackingHook = hook;
    }

    /** Runs the tracking hook, returning whether it handled the black carpet action. */
    public static boolean trackingToggle(ServerPlayer player, ServerLevel level, BlockPos pos) {
        TrackingHook hook = trackingHook;
        return hook != null && hook.handle(player, level, pos);
    }
}
