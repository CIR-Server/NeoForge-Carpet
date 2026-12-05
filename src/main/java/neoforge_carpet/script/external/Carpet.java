package neoforge_carpet.script.external;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.command.CarpetCommands;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.script.CarpetEventServer.Event;
import neoforge_carpet.script.CarpetScriptHost;
import neoforge_carpet.script.Module;
import neoforge_carpet.script.exception.LoadException;
import neoforge_carpet.script.value.MapValue;
import neoforge_carpet.script.value.StringValue;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.apache.maven.artifact.versioning.ComparableVersion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Connects the upstream Scarpet engine to this port's players, rules and Tab list. */
public final class Carpet {
    private static final String CARPET_VERSION = "1.4.147";
    private static final ThreadLocal<Boolean> SKIP_UPDATES = ThreadLocal.withInitial(() -> false);
    private static Event ruleChanges;

    private Carpet() {
    }

    public static Map<String, Component> getScarpetHeaders() {
        return MetricsHud.scriptHeaders();
    }

    public static Map<String, Component> getScarpetFooters() {
        return MetricsHud.scriptFooters();
    }

    public static void updateScarpetHUDs(MinecraftServer server, List<ServerPlayer> players) {
        players.forEach(MetricsHud::refreshScriptHud);
    }

    public static Component Messenger_compose(Object... messages) {
        return Messenger.c(messages);
    }

    public static void Messenger_message(CommandSourceStack source, Object... messages) {
        Messenger.m(source, messages);
    }

    public static ThreadLocal<Boolean> getImpendingFillSkipUpdates() {
        return SKIP_UPDATES;
    }

    public static Runnable startProfilerSection(String name) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) {
            return () -> {};
        }
        var profiler = server.getProfiler();
        profiler.push(name);
        return profiler::pop;
    }

    public static boolean isValidCarpetPlayer(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(ScarpetShapesPayload.TYPE);
    }

    public static String getPlayerStatus(ServerPlayer player) {
        return player instanceof CarpetPlayer ? "carpet" : "unknown";
    }

    public static MapValue getAllCarpetRules() {
        MapValue rules = new MapValue(List.of());
        CarpetCommands.ruleValues().forEach((name, value) -> rules.put(StringValue.of(name), StringValue.of(value)));
        return rules;
    }

    public static String getCarpetVersion() {
        return CARPET_VERSION;
    }

    public static String isModdedPlayer(Player player) {
        return player instanceof CarpetPlayer bot ? (bot.isShadow() ? "shadow" : "fake") : null;
    }

    public static boolean getFillUpdates() {
        return true;
    }

    public static Module fetchGlobalModule(String name, boolean allowLibraries) throws IOException {
        Path folder = FMLPaths.CONFIGDIR.get().resolve("carpet/scripts");
        if (!FMLLoader.getDist().isClient() || !Files.isDirectory(folder)) {
            return null;
        }
        try (var files = Files.list(folder)) {
            Path selected = files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equalsIgnoreCase(name + ".sc")
                            || allowLibraries && path.getFileName().toString().equalsIgnoreCase(name + ".scl"))
                    .findFirst().orElse(null);
            return selected == null ? null : Module.fromPath(selected);
        }
    }

    public static void addGlobalModules(List<String> names, boolean includeBuiltIns) throws IOException {
        Path folder = FMLPaths.CONFIGDIR.get().resolve("carpet/scripts");
        if (includeBuiltIns && FMLLoader.getDist().isClient() && Files.isDirectory(folder)) {
            try (var files = Files.list(folder)) {
                files.filter(Files::isRegularFile).map(path -> path.getFileName().toString().toLowerCase(Locale.ROOT))
                        .filter(name -> name.endsWith(".sc")).map(name -> name.substring(0, name.length() - 3))
                        .forEach(names::add);
            }
        }
    }

    public static void assertRequirementMet(CarpetScriptHost host, String modId, String required) {
        String current = modId.equals("carpet") ? CARPET_VERSION : ModList.get().getModContainerById(modId)
                .map(mod -> mod.getModInfo().getVersion().toString()).orElse(null);
        String minimum = required.strip().replaceFirst("^>=\\s*", "");
        if (current == null || new ComparableVersion(current).compareTo(new ComparableVersion(minimum)) < 0) {
            throw new LoadException(host.getVisualName() + " requires " + modId + " " + required);
        }
    }

    public static void initCarpetEvents() {
        ruleChanges = new Event("carpet_rule_changes", 2, true) {
            @Override
            public void handleAny(Object... args) {
                handler.call(() -> List.of(StringValue.of((String) args[1]), StringValue.of((String) args[2])),
                        () -> (CommandSourceStack) args[0]);
            }
        };
    }

    public static void ruleChanged(CommandSourceStack source, String name, String value) {
        if (ruleChanges != null && ruleChanges.isNeeded()) {
            ruleChanges.handleAny(source, name, value);
        }
    }
}
