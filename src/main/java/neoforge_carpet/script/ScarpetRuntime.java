package neoforge_carpet.script;

import neoforge_carpet.script.access.ScarpetServerAccess;
import neoforge_carpet.script.utils.ParticleParser;
import neoforge_carpet.script.value.BlockValue;
import neoforge_carpet.script.value.EntityValue;
import neoforge_carpet.script.value.NBTSerializableValue;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class ScarpetRuntime {
    private ScarpetRuntime() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(CarpetScriptServer::parseFunctionClasses));
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> {
            MinecraftServer server = event.getServer();
            access(server).neoforgeCarpet$setScarpet(new CarpetScriptServer(server));
        });
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> get(event.getServer()).initializeForWorld());
        NeoForge.EVENT_BUS.addListener(ScarpetRuntime::tick);
        ScarpetPlayerEvents.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                clearParserCaches();
                CarpetScriptServer runtime = get(event.getPlayerList().getServer());
                if (runtime != null) {
                    runtime.reAddCommands();
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && get(player.server) != null) {
                get(player.server).onPlayerJoin(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && get(player.server) != null) {
                get(player.server).onPlayerLoggedOut(player, Component.translatable("multiplayer.player.left", player.getDisplayName()));
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> clearParserCaches());
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> {
            MinecraftServer server = event.getServer();
            CarpetScriptServer runtime = get(server);
            if (runtime != null) {
                try {
                    runtime.onClose();
                } finally {
                    CarpetEventServer.Event.clearAllBuiltinEvents();
                    access(server).neoforgeCarpet$setScarpet(null);
                    if (ScriptHost.mainThread == Thread.currentThread()) {
                        ScriptHost.mainThread = null;
                    }
                }
            }
        });
    }

    private static void clearParserCaches() {
        BlockValue.resetCache();
        EntityValue.resetCache();
        NBTSerializableValue.resetCaches();
        ParticleParser.resetCache();
    }

    private static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        CarpetScriptServer runtime = get(server);
        if (runtime == null || !server.tickRateManager().runsNormally()) {
            return;
        }
        runtime.tick();
        if (CarpetEventServer.Event.TICK.isNeeded()) {
            CarpetEventServer.Event.TICK.onTick(server);
        }
        if (CarpetEventServer.Event.NETHER_TICK.isNeeded() && server.getLevel(Level.NETHER) != null) {
            CarpetEventServer.Event.NETHER_TICK.onTick(server);
        }
        if (CarpetEventServer.Event.ENDER_TICK.isNeeded() && server.getLevel(Level.END) != null) {
            CarpetEventServer.Event.ENDER_TICK.onTick(server);
        }
    }

    public static CarpetScriptServer get(MinecraftServer server) {
        return access(server).neoforgeCarpet$getScarpet();
    }

    private static ScarpetServerAccess access(MinecraftServer server) {
        return (ScarpetServerAccess) server;
    }
}
