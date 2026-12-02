package neoforge_carpet.rules.medium;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.players.PlayerList;
import net.neoforged.bus.api.IEventBus;

/**
 * Medium rules around world simulation, redstone, fluids and client-facing settings.
 *
 * <p>Most of these rules are enforced entirely by mixins
 * ({@code mixin/rules/world}, {@code mixin/client/rules/world}). The two distance rules
 * need live server state, so they are wired here: the rule change handler and the
 * startup pass call the same action, and {@link #clear()} drops the server reference.</p>
 *
 * <p>Ported from Carpet: NeoForged 1.0.8 (MIT); the upstream validators in
 * {@code CarpetSettings.ViewDistanceValidator}/{@code SimulationDistanceValidator}
 * are reproduced by {@link #applyViewDistance(int)} and
 * {@link #applySimulationDistance(int)}.</p>
 */
public final class MediumRulesWorld {
    private static boolean registered;
    private static MinecraftServer currentServer;

    private MediumRulesWorld() {
    }

    public static void register(IEventBus bus) {
        if (registered) {
            return;
        }
        registered = true;
        CarpetSettings.viewDistance.onChange(MediumRulesWorld::applyViewDistance);
        CarpetSettings.simulationDistance.onChange(MediumRulesWorld::applySimulationDistance);
    }

    public static void applyStartup(MinecraftServer server) {
        currentServer = server;
        applyViewDistance(CarpetSettings.viewDistance.value());
        applySimulationDistance(CarpetSettings.simulationDistance.value());
    }

    public static void clear() {
        currentServer = null;
    }

    /**
     * Mirrors {@code ViewDistanceValidator}: 0 (and 1) mean "use server.properties";
     * only dedicated servers can be changed at runtime.
     */
    private static void applyViewDistance(int ruleValue) {
        MinecraftServer server = currentServer;
        if (server == null) {
            return;
        }
        if (!server.isDedicatedServer()) {
            if (ruleValue != 0) {
                NeoForgeCarpet.LOGGER.warn(
                        "Carpet rule viewDistance can only be changed on a server; keeping server.properties value");
            }
            return;
        }
        int viewDistance = ruleValue >= 2 ? ruleValue : ((DedicatedServer) server).getProperties().viewDistance;
        PlayerList playerList = server.getPlayerList();
        if (playerList.getViewDistance() != viewDistance) {
            playerList.setViewDistance(viewDistance);
        }
    }

    /**
     * Mirrors {@code SimulationDistanceValidator}: 0 (and 1) mean "use server.properties";
     * only dedicated servers can be changed at runtime.
     */
    private static void applySimulationDistance(int ruleValue) {
        MinecraftServer server = currentServer;
        if (server == null) {
            return;
        }
        if (!server.isDedicatedServer()) {
            if (ruleValue != 0) {
                NeoForgeCarpet.LOGGER.warn(
                        "Carpet rule simulationDistance can only be changed on a server; keeping server.properties value");
            }
            return;
        }
        int simulationDistance = ruleValue >= 2 ? ruleValue : ((DedicatedServer) server).getProperties().simulationDistance;
        PlayerList playerList = server.getPlayerList();
        if (playerList.getSimulationDistance() != simulationDistance) {
            playerList.setSimulationDistance(simulationDistance);
        }
    }
}
