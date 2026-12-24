package neoforge_carpet;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import com.mojang.logging.LogUtils;
import neoforge_carpet.compat.CirRecoveryItems;
import neoforge_carpet.compat.CreateLoginNotices;
import neoforge_carpet.compat.RuleModRequirements;
import neoforge_carpet.compat.VanillaCommandPermissions;
import neoforge_carpet.compat.WorldEditRules;
import neoforge_carpet.command.CarpetCommands;
import neoforge_carpet.config.CarpetServerConfig;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.PerimeterScans;
import neoforge_carpet.metrics.ServerProfiles;
import neoforge_carpet.metrics.VillagerTracking;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.network.CreateDeckMotionPayload;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.player.BotInventoryUi;
import neoforge_carpet.player.BotRoster;
import neoforge_carpet.rules.compat.LimitedCreativeFlyRules;
import neoforge_carpet.rules.compat.OverstackedPickupWarningRules;
import neoforge_carpet.rules.logging.ExplosionLogHelper;
import neoforge_carpet.script.ScarpetRuntime;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

import java.util.List;
import java.util.Set;

@Mod(NeoForgeCarpet.MOD_ID)
public final class NeoForgeCarpet {
    public static final String MOD_ID = "neoforge_carpet";
    public static final String NETWORK_VERSION = "1.1.0";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final List<String> PLAYER_PERMISSION_OPTIONS = List.of("true", "false", "ops", "0", "1", "2", "3", "4");
    public static final Set<String> PLAYER_PERMISSIONS = Set.copyOf(PLAYER_PERMISSION_OPTIONS);
    public static final String DEFAULT_FAKE_PLAYER_CLEAR_INVENTORY = "firstSpawn";
    public static final List<String> FAKE_PLAYER_CLEAR_INVENTORY_OPTIONS =
            List.of("false", DEFAULT_FAKE_PLAYER_CLEAR_INVENTORY, "true");
    private static final ModConfigSpec CONFIG;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CarpetSettings.define(builder);
        CONFIG = builder.build();
    }

    public NeoForgeCarpet(ModContainer container, IEventBus modBus) {
        container.registerConfig(ModConfig.Type.SERVER, new CarpetServerConfig(CONFIG));
        container.registerConfig(ModConfig.Type.SERVER, neoforge_carpet.config.BossExperienceConfig.SPEC,
                "neoforge_carpet-boss-experience.toml");
        container.registerConfig(ModConfig.Type.SERVER, neoforge_carpet.config.Ae2GeneratorConfig.SPEC, "neoforge_carpet-ae2.toml");
        container.registerConfig(ModConfig.Type.SERVER, neoforge_carpet.config.ApothInvaderDimensionConfig.SPEC, "neoforge_carpet-dimensions.toml");
        CarpetLanguage.register(modBus);
        modBus.addListener(BotInventoryUi::register);
        modBus.addListener(ScarpetShapesPayload::register);
        modBus.addListener(CreateDeckMotionPayload::register);
        if (ModList.get().isLoaded("infernalmobs")) {
            modBus.addListener(neoforge_carpet.network.InfernalBossPayload::register);
            neoforge_carpet.rules.boss.ModdedBossBars.register();
        }
        modBus.addListener(neoforge_carpet.network.ClientVersionPayload::register);
        ScarpetRuntime.register(modBus);
        RuleHooks.init(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, neoforge_carpet.rules.ai.MobActivity::onTarget);
        NeoForge.EVENT_BUS.addListener(neoforge_carpet.rules.ai.MobActivity::onDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, neoforge_carpet.rules.boss.BossExperience::onDrop);
        neoforge_carpet.network.ClientRuleSync.register(modBus);
        neoforge_carpet.network.ClientVersionTracker.register();
        CarpetSettings.scriptsAppStore.onChange(NeoForgeCarpet::applyScriptsAppStore);
        CarpetSettings.commandLifeTime.onChange(LifetimeTracker::permissionChanged);
        NeoForge.EVENT_BUS.addListener(CarpetCommands::register);
        NeoForge.EVENT_BUS.addListener(VanillaCommandPermissions::onCommand);
        NeoForge.EVENT_BUS.addListener(MetricsHud::tick);
        if (ModList.get().isLoaded("create")) {
            NeoForge.EVENT_BUS.addListener(neoforge_carpet.compat.BearingOptimizer::explosion);
        }
        CreateLoginNotices.register();
        if (ModList.get().isLoaded("create_cir_addition")) {
            NeoForge.EVENT_BUS.addListener(CirRecoveryItems::tick);
            NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> CirRecoveryItems.resetNativeBin());
            NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> CirRecoveryItems.resetNativeBin());
        }
        NeoForge.EVENT_BUS.addListener(PerimeterScans::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LifetimeTracker::mobFinalizing);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LifetimeTracker::entityJoined);
        NeoForge.EVENT_BUS.addListener(LifetimeTracker::entityLeft);
        // Every native detonation can protect terrain while retaining damage and knockback.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ExplosionEvent.Detonate event) -> {
            if (!event.getLevel().isClientSide() && explosionNoBlockDamage()) {
                event.getAffectedBlocks().clear();
            }
            ExplosionLogHelper.onDetonate(event);
        });
        // Server config is loaded before the world starts, so this is the Carpet
        // startup-override pass: rules that need to touch live state apply once here.
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            CarpetSettings.migrateLegacyPermissions(CONFIG);
            applyScriptsAppStore(CarpetSettings.scriptsAppStore.value());
            RuleHooks.applyStartup(event.getServer());
            BotRoster.restoreResidents(event.getServer());
            WorldEditRules.install();
            if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) {
                logStartup(container.getModInfo().getVersion().toString());
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> BotRoster.rememberResidents(event.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MetricsHud.remove(player);
                LimitedCreativeFlyRules.clearPending(player.getUUID());
                OverstackedPickupWarningRules.clearWarnings(player.getUUID());
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            MetricsHud.clear();
            LimitedCreativeFlyRules.clearAllPending();
            OverstackedPickupWarningRules.clearAllWarnings();
            ServerProfiles.clear(event.getServer());
            PerimeterScans.clear(event.getServer());
            VillagerTracking.reset(event.getServer());
            LifetimeTracker.clear(event.getServer());
            HopperCounter.clearAll();
            RuleHooks.clear();
            CarpetSettings.clearSessionValues();
        });
    }

    private static void logStartup(String version) {
        String separator = "-".repeat(64);
        LOGGER.info(separator);
        """
                ╔════ ╔═══╗ ╔═══╗ ╔═══╗ ╔════ ══╦══
                ║     ║   ║ ║   ║ ║   ║ ║       ║
                ║     ╠═══╣ ╠═╦═╝ ╠═══╝ ╠═══    ║
                ║     ║   ║ ║  ╲  ║     ║       ║
                ╚════ ║   ║ ║   ╲ ║     ╚════   ║
                """.lines().forEach(LOGGER::info);
        LOGGER.info(separator);
        LOGGER.info("NeoForge Carpet v{} | Dedicated server | Initialization complete", version);
        var changed = CarpetSettings.nonDefault().stream().filter(RuleModRequirements::available).toList();
        LOGGER.info("Non-default rules: {}", changed.size());
        for (var rule : changed) {
            String value = rule.asString();
            // Free-form strings can contain a private store URL, team details or line breaks.
            if (rule.defaultValue instanceof String && !rule.options.contains(value)) {
                value = "<custom>";
            }
            LOGGER.info("  {} = {}", RuleModRequirements.Group.primary(rule).path(rule), value);
        }
    }

    public static boolean hopperCountersEnabled() {
        return CarpetSettings.hopperCounters.value();
    }

    /**
     * Explosion seam contributed by the Codex side of the merge: keep blocks intact while
     * preserving entity damage and knockback.
     */
    public static boolean explosionNoBlockDamage() {
        return CarpetSettings.explosionNoBlockDamage.value();
    }

    public static void setHopperCountersEnabled(boolean enabled) {
        CarpetSettings.hopperCounters.apply(enabled);
    }

    public static boolean canUsePlayerCommands(CommandSourceStack source) {
        return permits(source, CarpetSettings.commandPlayer.value());
    }

    public static boolean permits(CommandSourceStack source, String permission) {
        return CarpetSettings.permits(source, permission);
    }

    public static String playerCommandPermission() {
        return CarpetSettings.commandPlayer.value();
    }

    public static void setPlayerCommandPermission(String permission) {
        CarpetSettings.commandPlayer.apply(permission);
    }

    public static String distanceCommandPermission() {
        return CarpetSettings.commandDistance.value();
    }

    public static void setDistanceCommandPermission(String permission) {
        CarpetSettings.commandDistance.apply(permission);
    }

    public static String scriptCommandPermission() {
        return CarpetSettings.commandScript.value();
    }

    public static void setScriptCommandPermission(String permission) {
        CarpetSettings.commandScript.apply(permission);
    }

    public static String scriptExecutionPermission() {
        return CarpetSettings.commandScriptACE.value();
    }

    public static void setScriptExecutionPermission(String permission) {
        CarpetSettings.commandScriptACE.apply(permission);
    }

    public static boolean scriptsAutoload() {
        return CarpetSettings.scriptsAutoload.value();
    }

    public static void setScriptsAutoload(boolean enabled) {
        CarpetSettings.scriptsAutoload.apply(enabled);
    }

    public static boolean allowSpawningOfflinePlayers() {
        return CarpetSettings.allowSpawningOfflinePlayers.value();
    }

    public static void setAllowSpawningOfflinePlayers(boolean allowed) {
        CarpetSettings.allowSpawningOfflinePlayers.apply(allowed);
    }

    public static boolean allowListingFakePlayers() {
        return CarpetSettings.allowListingFakePlayers.value();
    }

    public static void setAllowListingFakePlayers(boolean allowed) {
        CarpetSettings.allowListingFakePlayers.apply(allowed);
    }

    public static boolean allowSpawningWhitelistedPlayers() {
        return CarpetSettings.allowSpawningWhitelistedPlayers.value();
    }

    public static void setAllowSpawningWhitelistedPlayers(boolean allowed) {
        CarpetSettings.allowSpawningWhitelistedPlayers.apply(allowed);
    }

    public static String fakePlayerClearInventory() {
        return CarpetSettings.fakePlayerClearInventory.value();
    }

    public static void setFakePlayerClearInventory(String mode) {
        CarpetSettings.fakePlayerClearInventory.apply(mode);
    }

    private static void applyScriptsAppStore(String value) {
        if (value == null || value.isBlank() || value.equals("none")) {
            neoforge_carpet.script.utils.AppStoreManager.setScarpetRepoLink(null);
            return;
        }
        String trimmed = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
        neoforge_carpet.script.utils.AppStoreManager.setScarpetRepoLink(
                "https://api.github.com/repos/" + trimmed + "/");
    }
}
