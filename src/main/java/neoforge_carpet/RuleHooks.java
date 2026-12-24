package neoforge_carpet;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;

/**
 * Central wiring point for rule behaviour.
 *
 * <p>Each area registers its own NeoForge listeners from here so the main mod class
 * stays small. {@link #applyStartup} runs after the server config has loaded, which
 * is the Carpet startup-override pass for rules that need to touch live state.</p>
 */
public final class RuleHooks {
    private static boolean initialized;

    private RuleHooks() {
    }

    public static void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        neoforge_carpet.rules.medium.MediumRulesSpawn.register(modBus);
        neoforge_carpet.rules.medium.MediumRulesWorld.register(modBus);
        neoforge_carpet.rules.commands.CommandRules.register(modBus);
        neoforge_carpet.rules.logging.LoggingRules.register(modBus);
        neoforge_carpet.rules.pvp.PvpRules.register();
        neoforge_carpet.rules.compat.LimitedCreativeFlyRules.register();
        neoforge_carpet.rules.compat.CarryOnSpectatorRules.register();
        neoforge_carpet.rules.boss.BossCombatHandler.register();
        neoforge_carpet.rules.compat.ApotheosisInvaderDrops.register();
        neoforge_carpet.rules.compat.ApothInvaderCataclysmRules.register();
        neoforge_carpet.rules.compat.CreateDieselOilMarkRules.register();
        neoforge_carpet.rules.compat.CreateDieselOilResetRules.register();
        neoforge_carpet.rules.compat.IronGolemArmorRules.register();
        neoforge_carpet.rules.EntityHeightGuard.register();
        neoforge_carpet.rules.ProjectileLifetime.register();
        neoforge_carpet.rules.MobSpawnNetheriteGearRules.register();
        neoforge_carpet.rules.compat.IronGolemRageRules.register();
        neoforge_carpet.rules.compat.PhysicsStructureBedRules.register();
        neoforge_carpet.rules.compat.ThunderstormCreeperRules.register();
        neoforge_carpet.rules.compat.OreDropLimitRules.register();
        neoforge_carpet.rules.r1.R1WorldRules.register(modBus);
        neoforge_carpet.rules.r1.R1BlockRules.register(modBus);
        neoforge_carpet.rules.r1.R1InteractionRules.register(modBus);
        neoforge_carpet.rules.scarpet.ScarpetRuleEvents.register();
    }

    public static void applyStartup(MinecraftServer server) {
        run("medium-spawn", () -> neoforge_carpet.rules.medium.MediumRulesSpawn.applyStartup(server));
        run("medium-world", () -> neoforge_carpet.rules.medium.MediumRulesWorld.applyStartup(server));
        run("commands", () -> neoforge_carpet.rules.commands.CommandRules.applyStartup(server));
        run("logging", () -> neoforge_carpet.rules.logging.LoggingRules.applyStartup(server));
        run("pvp", () -> neoforge_carpet.rules.pvp.PvpRules.applyStartup(server));
        run("r1-world", () -> neoforge_carpet.rules.r1.R1WorldRules.applyStartup(server));
        run("r1-block", () -> neoforge_carpet.rules.r1.R1BlockRules.applyStartup(server));
        run("r1-interaction", () -> neoforge_carpet.rules.r1.R1InteractionRules.applyStartup(server));
    }

    public static void clear() {
        run("medium-spawn", neoforge_carpet.rules.medium.MediumRulesSpawn::clear);
        run("medium-world", neoforge_carpet.rules.medium.MediumRulesWorld::clear);
        run("commands", neoforge_carpet.rules.commands.CommandRules::clear);
        run("logging", neoforge_carpet.rules.logging.LoggingRules::clear);
        run("pvp", neoforge_carpet.rules.pvp.PvpRules::clear);
        run("r1-world", neoforge_carpet.rules.r1.R1WorldRules::clear);
        run("r1-block", neoforge_carpet.rules.r1.R1BlockRules::clear);
        run("r1-interaction", neoforge_carpet.rules.r1.R1InteractionRules::clear);
    }

    private static void run(String area, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            NeoForgeCarpet.LOGGER.error("Carpet rule hook failed: " + area, ex);
        }
    }
}
