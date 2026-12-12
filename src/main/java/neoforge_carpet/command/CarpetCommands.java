package neoforge_carpet.command;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.compat.RuleModRequirements;
import neoforge_carpet.counter.CreateCounterCommands;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.counter.YieldCalculator;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.ServerMetrics;
import neoforge_carpet.metrics.lifetime.DynamicCommands;
import neoforge_carpet.metrics.lifetime.LifetimeCommands;
import neoforge_carpet.network.ClientVersionPayload;
import neoforge_carpet.network.ClientVersionTracker;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.rules.compat.LimitedCreativeFlyRules;
import neoforge_carpet.rules.compat.SpectatorRules;
import neoforge_carpet.rules.pvp.PvpRules;
import neoforge_carpet.script.ScriptCommand;
import neoforge_carpet.script.external.Carpet;
import neoforge_carpet.rules.boss.BossCombatHandler;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandResultCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class CarpetCommands {
    private static final Set<String> HIGHLY_DISCOURAGED_RULES = Set.of(
            "createDeployerKeepsGantryScaffolding", "ceiPrinterNoExperienceCost");
    private static final Set<String> YELLOW_WARNING_RULES = Set.of("physicsStructureBedsDisabled");
    private static final Set<String> CLIENT_REQUIRED_RULES = Set.of(
            "allowLimitedCreativeFly", "creativeNoClip", "fogOff", "smoothClientAnimations",
            "structureBlockOutlineDistance", "structureBlockLimit", "creativeFlySpeed", "creativeFlyDrag",
            "allowExtendedMaxHealth", "stackableShulkerBoxes", "compressedEggs", "compressedPearl",
            "compressedBucket");
    private static final Set<String> REFRESHES_COMMANDS = Set.of(
            "commandSpawn", "commandLog", "commandProfile", "commandInfo", "commandPerimeterInfo",
            "commandDraw", "commandTrackAI", "commandLifeTime", "commandDynamicRemove", "commandDynamicQuery",
            "commandBot", "commandTick", "commandLocate", "hopperCounters", "createTransferCounters",
            "cirCleanup", "cirForceCleanup", "cirSetHome", "ae2Generators",
            "cirRedstoneLinkOptimization", "cirQuantumScan", "coeLocate", "cdgOilLocate", "fakePlayerJoinTeams");

    private CarpetCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        var dispatcher = event.getDispatcher();
        var carpet = literal("carpet")
                .executes(context -> ruleOverview(context.getSource()))
                .then(literal("list")
                        .executes(context -> listRules(context.getSource(), ""))
                        .then(literal("defaults")
                                .executes(context -> listDefaults(context.getSource())))
                        .then(argument("tag", StringArgumentType.greedyString())
                                .suggests(CarpetCommands::suggestRuleSearch)
                                .executes(context -> listRules(context.getSource(),
                                        StringArgumentType.getString(context, "tag")))))
                .then(literal("setDefault")
                        .requires(CarpetCommands::canEditRules)
                        .then(argument("rule", StringArgumentType.word())
                                .suggests((context, builder) -> suggestMatches(
                                        CarpetSettings.rules().stream().filter(CarpetCommands::commandRuleVisible)
                                                .map(rule -> rule.name), builder))
                                .then(argument("value", StringArgumentType.greedyString())
                                        .suggests(CarpetCommands::suggestRuleValues)
                                        .executes(context -> setDefault(context.getSource(),
                                                findRule(context), StringArgumentType.getString(context, "value"))))))
                .then(literal("removeDefault")
                        .requires(CarpetCommands::canEditRules)
                        .then(argument("rule", StringArgumentType.word())
                                .suggests((context, builder) -> suggestMatches(
                                        CarpetSettings.savedDefaults().stream().filter(CarpetCommands::commandRuleVisible)
                                                .map(rule -> rule.name), builder))
                                .executes(context -> removeDefault(context.getSource(),
                                        findRule(context)))))
                .then(literal("version")
                        .executes(context -> version(context.getSource())))
                .then(literal("check")
                        .executes(context -> ClientCheckCommand.check(context.getSource())))
                .then(literal("tps")
                        .executes(context -> reply(context.getSource(),
                                ServerMetrics.tps(context.getSource().getServer()))))
                .then(literal("mobcaps")
                        .executes(context -> mobcaps(context.getSource(), context.getSource().getLevel()))
                        .then(argument("dimension", DimensionArgument.dimension())
                                .suggests((context, builder) -> suggestMatches(
                                        context.getSource().getServer().levelKeys().stream()
                                                .map(key -> key.location().toString()), builder))
                                .executes(context -> mobcaps(context.getSource(),
                                        DimensionArgument.getDimension(context, "dimension")))))
                .then(counter(true))
                .then(ServerOwnerCommands.setOwner())
                .then(argument("rule", StringArgumentType.word())
                        .suggests(CarpetCommands::suggestRoot)
                        .executes(CarpetCommands::inspectOrFindRule)
                        .then(argument("value", StringArgumentType.greedyString())
                                .requires(CarpetCommands::canEditRules)
                                .suggests(CarpetCommands::suggestRuleValues)
                                .executes(context -> changeRule(context.getSource(), findRule(context),
                                        StringArgumentType.getString(context, "value")))));
        for (Setting<?> rule : CarpetSettings.rules()) {
            if (RuleModRequirements.available(rule)) {
                carpet.then(ruleCommand(rule));
            }
        }
        if (BossCombatHandler.available()) {
            carpet.then(literal("bossguard")
                    .requires(source -> source.hasPermission(2))
                    .then(literal("reload").executes(context -> BossCombatHandler.reload(context.getSource()))));
        }
        carpet.then(Ae2GeneratorCommands.command());
        dispatcher.register(carpet);
        dispatcher.register(literal("cleanup")
                .requires(source -> CarpetSettings.permits(source, CarpetSettings.commandItemCleanup.value()))
                .executes(context -> itemCleanup(context.getSource())));
        dispatcher.register(literal("xpcleanup")
                .requires(source -> CarpetSettings.permits(source, CarpetSettings.commandExperienceCleanup.value()))
                .executes(context -> experienceCleanup(context.getSource())));
        dispatcher.register(ServerOwnerCommands.query());
        dispatcher.register(counter(false).requires(source -> CarpetSettings.hopperCounters.value()
                || CarpetSettings.createTransferCounters.value() && ModList.get().isLoaded("create")));
        LogCommands.register(dispatcher);
        ProfileCommands.register(dispatcher);
        PerimeterCommands.register(dispatcher, event.getBuildContext());
        TrackCommands.register(dispatcher, event.getBuildContext());
        LifetimeCommands.register(dispatcher);
        DynamicCommands.register(dispatcher);
        LanguageCommands.register(dispatcher);
        PlayerCommands.register(dispatcher);
        BotCommands.register(dispatcher);
        DrawCommands.register(dispatcher, event.getBuildContext());
        new DistanceCommands().register(dispatcher);
        ScriptCommand.register(dispatcher, event.getBuildContext());
        LimitedCreativeFlyRules.register(dispatcher);
        SpectatorRules.register(dispatcher);
    }

    private static boolean canUseCarpet(CommandSourceStack source) {
        return CarpetSettings.permits(source, CarpetSettings.carpetCommandPermissionLevel.value());
    }

    private static boolean canEditRules(CommandSourceStack source) {
        return canUseCarpet(source) && !CarpetSettings.locked();
    }

    private static boolean canEditRule(CommandSourceStack source, Setting<?> rule) {
        return canEditRules(source) && source.hasPermission(rule.minimumPermission());
    }
    public static Map<String, String> ruleValues() {
        Map<String, String> values = new java.util.LinkedHashMap<>();
        CarpetSettings.rules().stream().filter(RuleModRequirements::available)
                .forEach(rule -> values.put(rule.name, rule.asString()));
        return values;
    }

    private static int version(CommandSourceStack source) {
        String server = ClientVersionPayload.localVersion();
        if (!(source.getEntity() instanceof ServerPlayer player) || player.connection.getConnection().isMemoryConnection()) {
            return reply(source, Component.literal("NeoForge Carpet " + server));
        }
        CarpetLanguage language = CarpetLanguage.forSource(source);
        var status = ClientVersionTracker.status(player);
        String client = switch (status) {
            case COMPATIBLE -> ClientVersionTracker.version(player);
            case TOO_OLD -> language.text("version.old", ClientVersionTracker.version(player)).getString();
            case NO_CHANNEL -> language.string("version.unavailable");
            case WAITING -> language.string("version.waiting");
            case TIMED_OUT -> language.string("version.timeout");
            case LEGACY_CHANNELS -> language.string("version.unreported");
        };
        return reply(source, language.text("version.server", server).withStyle(ChatFormatting.GREEN)
                .append(Component.literal("  ·  ").withStyle(ChatFormatting.GRAY))
                .append(language.text("version.client", client)
                        .withStyle(status.compatible() ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));
    }

    private static int ruleOverview(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String version = ClientVersionPayload.localVersion();
        reply(source, Component.literal("NeoForge Carpet " + version + "  ")
                .append(menuLink(language, "rules.all", "/carpet list"))
                .append("  ").append(menuLink(language, "rules.defaults", "/carpet list defaults"))
                .append("  ").append(commandLink("[TPS]", "/carpet tps"))
                .append("  ").append(menuLink(language, "rules.mobcaps", "/carpet mobcaps"))
                .append("  ").append(menuLink(language, "rules.counter", "/carpet counter"))
                .append("  ").append(menuLink(language, "language.label", "/language")));
        MutableComponent categories = language.text("rules.categories");
        visibleCategories().forEach(category -> {
            String label = language.string("rules.category." + category, category);
            categories.append("  ").append(commandLink("[" + label + "]", "/carpet list " + category));
        });
        reply(source, categories);
        for (Setting<?> rule : CarpetSettings.nonDefault()) {
            if (RuleModRequirements.available(rule)) {
                reply(source, ruleSummary(rule, rule.asString()));
            }
        }
        return 1;
    }

    private static int listRules(CommandSourceStack source, String query) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String search = query.strip().toLowerCase(Locale.ROOT);
        int matches = 0;
        for (Setting<?> rule : CarpetSettings.rules()) {
            if (RuleModRequirements.available(rule) && matchesRule(rule, language, search)) {
                matches += reply(source, ruleSummary(rule, rule.asString()));
            }
        }
        if (matches == 0) {
            source.sendFailure(language.text("rules.no_match"));
        }
        return matches;
    }

    private static int listDefaults(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        reply(source, language.text("rules.list_defaults_header"));
        int count = 0;
        for (Setting<?> rule : CarpetSettings.savedDefaults()) {
            if (RuleModRequirements.available(rule)) {
                count += reply(source, ruleSummary(rule, Setting.format(rule.startupValue())));
            }
        }
        if (count == 0) {
            reply(source, language.text("rules.no_defaults"));
        }
        return count;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ruleCommand(Setting<?> rule) {
        var command = literal(rule.name).executes(context -> showRule(context.getSource(), rule, false));
        if (rule.defaultValue instanceof Boolean) {
            return command.then(argument("enabled", BoolArgumentType.bool())
                    .requires(CarpetCommands::canEditRules)
                    .suggests((context, builder) -> suggestMatches(rule.suggestions().stream(), builder))
                    .executes(context -> changeRule(context.getSource(), rule,
                            Boolean.toString(BoolArgumentType.getBool(context, "enabled")))));
        }
        return command.then(argument("value", StringArgumentType.greedyString())
                .requires(CarpetCommands::canEditRules)
                .suggests((context, builder) -> suggestMatches(rule.suggestions().stream(), builder))
                .executes(context -> changeRule(context.getSource(), rule, StringArgumentType.getString(context, "value"))));
    }

    private static int inspectOrFindRule(CommandContext<CommandSourceStack> context) {
        Setting<?> rule = findRule(context);
        return rule == null ? listRules(context.getSource(), StringArgumentType.getString(context, "rule"))
                : showRule(context.getSource(), rule, false);
    }

    private static Setting<?> findRule(CommandContext<CommandSourceStack> context) {
        Setting<?> rule = CarpetSettings.find(StringArgumentType.getString(context, "rule"));
        return commandRuleVisible(rule) ? rule : null;
    }

    private static boolean commandRuleVisible(Setting<?> rule) {
        return rule != CarpetSettings.apothBossGuard || BossCombatHandler.available();
    }

    private static Stream<String> visibleCategories() {
        return CarpetSettings.categories().stream()
                .filter(category -> !category.equals("apotheosis") || BossCombatHandler.available());
    }

    private static int changeRule(CommandSourceStack source, Setting<?> rule, String value) {
        if (rule == null) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.unknown_rule"));
            return 0;
        }
        if (!tryApplyRule(source, rule, value, false)) {
            return 0;
        }
        Carpet.ruleChanged(source, rule.name, value);
        announceRuleChange(source, rule);
        refreshCommands(source, rule);
        return showRule(source, rule, true);
    }

    private static int setDefault(CommandSourceStack source, Setting<?> rule, String value) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (rule == null) {
            source.sendFailure(language.text("rules.unknown_rule"));
            return 0;
        }
        if (!tryApplyRule(source, rule, value, true)) {
            return 0;
        }
        Carpet.ruleChanged(source, rule.name, value);
        announceRuleChange(source, rule);
        refreshCommands(source, rule);
        reply(source, language.text("rules.default_set", rule.name, rule.asString()));
        return showRule(source, rule, false);
    }

    private static int removeDefault(CommandSourceStack source, Setting<?> rule) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (rule == null) {
            source.sendFailure(language.text("rules.unknown_rule"));
            return 0;
        }
        if (!tryApplyRule(source, rule, rule.formattedDefault(), true)) {
            return 0;
        }
        Carpet.ruleChanged(source, rule.name, rule.formattedDefault());
        announceRuleChange(source, rule);
        refreshCommands(source, rule);
        reply(source, language.text("rules.default_removed", rule.name));
        return showRule(source, rule, false);
    }

    private static void announceRuleChange(CommandSourceStack source, Setting<?> rule) {
        String mode = CarpetSettings.announceSettingChanges.value();
        if (mode.equals("false") || source.getServer() == null) {
            return;
        }
        String actor = source.getTextName();
        var author = source.getPlayer();
        for (var player : source.getServer().getPlayerList().getPlayers()) {
            if (player == author || mode.equals("ops") && !player.hasPermissions(1)) {
                continue;
            }
            MutableComponent message = Component.literal("[Carpet] ").withStyle(ChatFormatting.GOLD)
                    .append(CarpetLanguage.forPlayer(player)
                            .text("rules.announce_change", actor, rule.name, rule.asString())
                            .withStyle(ChatFormatting.YELLOW));
            player.sendSystemMessage(message);
        }
    }

    private static boolean applyInvaderModEquipment(CommandSourceStack source, Setting<String> rule,
                                                    String value, boolean saveDefault) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String raw = value.strip();
        if (!raw.equals("false") && !raw.equals("true")) {
            if (raw.contains(":") || !raw.matches("[a-z0-9_.-]+")
                    || !ModList.get().isLoaded(raw)) {
                rule.setFromString("false", saveDefault);
                source.sendFailure(language.text("rules.invader_no_mod_invalid", raw));
                return false;
            }
            String current = rule.value();
            if (current.equals("true")) {
                source.sendFailure(language.text("rules.invader_no_mod_duplicate", raw));
                return false;
            }
            if (neoforge_carpet.rules.compat.InvaderEquipmentRules.contains(current, raw)) {
                source.sendFailure(language.text("rules.invader_no_mod_duplicate", raw));
                return false;
            }
            raw = neoforge_carpet.rules.compat.InvaderEquipmentRules.append(current, raw);
        }
        try {
            rule.setFromString(raw, saveDefault);
            return true;
        } catch (RuntimeException ex) {
            source.sendFailure(language.text("rules.invalid_value", rule.name, value));
            return false;
        }
    }

    private static boolean clientFeatureEnabled(Setting<?> rule, String value) {
        if (rule.defaultValue instanceof Boolean defaultValue) {
            return Boolean.parseBoolean(value.strip()) && !defaultValue;
        }
        return !value.strip().equals(String.valueOf(rule.defaultValue));
    }

    private static boolean tryApplyRule(CommandSourceStack source, Setting<?> rule, String value, boolean saveDefault) {
        String before = rule.asString();
        if (!canEditRule(source, rule)) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.rule_permission_denied", rule.name));
            return false;
        }
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && CLIENT_REQUIRED_RULES.contains(rule.name) && clientFeatureEnabled(rule, value)
                && !ClientVersionTracker.compatible(player)) {
            source.sendFailure(CarpetLanguage.forSource(source).text(ClientVersionTracker.failureKey(player))
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if ((rule == CarpetSettings.allowWorldEditInSurvival || rule == CarpetSettings.allowCompassTp)
                && !ModList.get().isLoaded("worldedit") && Boolean.parseBoolean(value.strip())) {
            ((Setting<Boolean>) rule).apply(false);
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.worldedit_required"));
            return false;
        }
        if ((rule == CarpetSettings.createTransferCounters || rule == CarpetSettings.createContraptionOverflow
                || rule == CarpetSettings.createContraptionDrillStoneHardness
                || rule == CarpetSettings.createContraptionDrillRemovesLava
                || rule == CarpetSettings.createDeployerKeepsGantryScaffolding
                || rule == CarpetSettings.createTrainControlPermission) && !ModList.get().isLoaded("create")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.create_required"));
            return false;
        }
        if (rule == CarpetSettings.apothBossSpawnerBreakable
                && !ModList.get().isLoaded("apotheosis")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.apoth_required"));
            return false;
        }
        if (rule == CarpetSettings.apothBossDungeonDisabled
                && !ModList.get().isLoaded("apotheosis")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.apoth_required"));
            return false;
        }
        if (rule == CarpetSettings.apothInvaderSpawnDisabled
                && !ModList.get().isLoaded("apotheosis")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.apoth_required"));
            return false;
        }
        if (rule == CarpetSettings.apothInvaderCataclysmDisabled
                && (!ModList.get().isLoaded("apotheosis") || !ModList.get().isLoaded("cataclysm"))) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.cataclysm_invader_required"));
            return false;
        }
        if ((rule == CarpetSettings.apothInvaderNoModWeapon
                || rule == CarpetSettings.apothInvaderNoModArmor)
                && !ModList.get().isLoaded("apotheosis")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.apoth_required"));
            return false;
        }
        if ((rule == CarpetSettings.apothInvaderExtraMaterial || rule == CarpetSettings.apothBossGuard)
                && !ModList.get().isLoaded("apotheosis")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.apoth_required"));
            return false;
        }
        if (rule == CarpetSettings.carryOnSpectatorNoCarry
                && !ModList.get().isLoaded("carryon")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.carryon_required"));
            return false;
        }
        if (rule == CarpetSettings.physicsStructureBedsDisabled
                && !ModList.get().isLoaded("sable")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.sable_required"));
            return false;
        }
        if ((rule == CarpetSettings.ccaBlazeExtinguishAfterSuperheat
                || rule == CarpetSettings.ccaBlazeClearFluidOnExtinguish)
                && !ModList.get().isLoaded("createaddition")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.createaddition_required"));
            return false;
        }
        if (rule == CarpetSettings.coeLocate && !ModList.get().isLoaded("createoreexcavation")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.createoreexcavation_required"));
            return false;
        }
        if (rule == CarpetSettings.fakePlayerJoinTeams && !ModList.get().isLoaded("ftbteams")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.ftbteams_required"));
            return false;
        }
        if ((rule == CarpetSettings.createDieselUndergroundOilInfinite
                || rule == CarpetSettings.createDieselDistillationEfficiency || rule == CarpetSettings.cdgOilLocate)
                && !ModList.get().isLoaded("createdieselgenerators")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.createdieselgenerators_required"));
            return false;
        }
        if ((rule == CarpetSettings.ceiLightningMoreSuperExperienceBlocks
                || rule == CarpetSettings.ceiPrinterNoExperienceCost || rule == CarpetSettings.ceiGemCutAllowance)
                && !ModList.get().isLoaded("create_enchantment_industry")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.cei_required"));
            return false;
        }
        if (rule == CarpetSettings.ceiGemCutAllowance && !ModList.get().isLoaded("apotheosis")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.apoth_required"));
            return false;
        }
        if ((rule == CarpetSettings.cirCleanup || rule == CarpetSettings.cirForceCleanup || rule == CarpetSettings.cirSetHome
                || rule == CarpetSettings.cirRedstoneLinkOptimization
                || rule == CarpetSettings.cirQuantumScan) && !ModList.get().isLoaded("create_cir_addition")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.cir_required"));
            return false;
        }
        if (rule == CarpetSettings.apothInvaderNoModWeapon
                || rule == CarpetSettings.apothInvaderNoModArmor) {
            return applyInvaderModEquipment(source, (Setting<String>) rule, value, saveDefault);
        }
        try {
            if (rule == CarpetSettings.disablePVP) {
                PvpRules.changeDisableSetting(source.getServer(), CarpetSettings.disablePVP.parse(value), saveDefault);
            } else if (rule == CarpetSettings.tntRandomRange && !CarpetSettings.optimizedTNT.value()
                    && CarpetSettings.tntRandomRange.parse(value) >= 0.0) {
                source.sendFailure(CarpetLanguage.forSource(source).text("rules.tnt_random_range_needs_optimization"));
                return false;
            } else {
                rule.setFromString(value, saveDefault);
            }
            return true;
        } catch (IOException ex) {
            NeoForgeCarpet.LOGGER.error("Could not save the PvP setting to server.properties", ex);
            source.sendFailure(CarpetLanguage.forSource(source).text("pvp.save_failed"));
        } catch (RuntimeException ex) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.invalid_value", rule.name, value));
        }
        return false;
    }

    private static void refreshCommands(CommandSourceStack source, Setting<?> rule) {
        if (!REFRESHES_COMMANDS.contains(rule.name)) {
            return;
        }
        var server = source.getServer();
        for (var player : server.getPlayerList().getPlayers()) {
            if (!(player instanceof CarpetPlayer)) {
                server.getCommands().sendCommands(player);
            }
        }
    }

    private static CompletableFuture<Suggestions> suggestRoot(CommandContext<CommandSourceStack> context,
                                                               SuggestionsBuilder builder) {
        Stream<String> subcommands = Stream.of("list", "version", "check", "tps", "mobcaps", "counter");
        if (canEditRules(context.getSource())) {
            subcommands = Stream.concat(subcommands, Stream.of("setDefault", "removeDefault"));
        }
        if (BossCombatHandler.available() && context.getSource().hasPermission(2)) {
            subcommands = Stream.concat(subcommands, Stream.of("bossguard"));
        }
        return suggestMatches(Stream.concat(subcommands, CarpetSettings.rules().stream()
                .filter(RuleModRequirements::available).map(rule -> rule.name)), builder);
    }

    private static CompletableFuture<Suggestions> suggestRuleSearch(CommandContext<CommandSourceStack> context,
                                                                     SuggestionsBuilder builder) {
        String query = builder.getRemainingLowerCase().strip();
        CarpetLanguage language = CarpetLanguage.forSource(context.getSource());
        if ("defaults".contains(query)) {
            builder.suggest("defaults");
        }
        visibleCategories().filter(category -> category.contains(query)).forEach(builder::suggest);
        CarpetSettings.rules().stream()
                .filter(RuleModRequirements::available)
                .filter(rule -> matchesRule(rule, language, query))
                .map(rule -> rule.name).forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static boolean matchesRule(Setting<?> rule, CarpetLanguage language, String search) {
        return rule.name.toLowerCase(Locale.ROOT).contains(search) || rule.categories.contains(search)
                || language.string(rule.description).toLowerCase(Locale.ROOT).contains(search);
    }

    private static CompletableFuture<Suggestions> suggestRuleValues(CommandContext<CommandSourceStack> context,
                                                                     SuggestionsBuilder builder) {
        Setting<?> rule = findRule(context);
        return rule == null ? builder.buildFuture() : suggestMatches(rule.suggestions().stream(), builder);
    }

    private static CompletableFuture<Suggestions> suggestMatches(Stream<String> candidates, SuggestionsBuilder builder) {
        String query = builder.getRemainingLowerCase();
        candidates.filter(name -> name.toLowerCase(Locale.ROOT).contains(query)).forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static MutableComponent ruleSummary(Setting<?> rule, String value) {
        return Component.empty().append(commandLink(rule.name, "/carpet " + rule.name))
                .append("  " + value);
    }

    private static MutableComponent ruleWarning(Setting<?> rule, CarpetLanguage language) {
        if (HIGHLY_DISCOURAGED_RULES.contains(rule.name)) {
            return language.text("rules.survival_warning")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        }
        if (YELLOW_WARNING_RULES.contains(rule.name)) {
            return language.text("rules.physics_structure_bed_warning")
                    .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
        }
        return null;
    }

    private static int showRule(CommandSourceStack source, Setting<?> rule, boolean offerSave) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String current = rule.asString();
        MutableComponent details = ruleSummary(rule, current);
        MutableComponent warning = ruleWarning(rule, language);
        if (warning != null) {
            details.append("  ").append(warning);
        }
        details.append("  ")
                .append(language.text("rules.default", Setting.format(rule.startupValue()), language.string(rule.description)));
        if (canEditRules(source)) {
            for (String value : rule.suggestions()) {
                String label = rule.defaultValue instanceof Boolean
                        ? language.string(value.equals("true") ? "rules.enable" : "rules.disable")
                        : value;
                details.append("  ").append(commandLink("[" + label + "]",
                        "/carpet " + rule.name + " " + value));
            }
            if (offerSave) {
                details.append("  ").append(menuLink(language, "rules.set_default",
                        "/carpet setDefault " + rule.name + " " + current));
            }
        }
        return reply(source, details);
    }

    static MutableComponent commandLink(String label, String command) {
        return Component.literal(label).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    static MutableComponent menuLink(CarpetLanguage language, String key, String command) {
        return commandLink("[" + language.string(key) + "]", command);
    }

    // Adapted from Carpet: NeoForged's CounterCommand.
    private static LiteralArgumentBuilder<CommandSourceStack> counter(boolean carpetSubcommand) {
        LiteralArgumentBuilder<CommandSourceStack> command = literal("counter")
                .executes(context -> YieldCalculator.counterTutorial(context.getSource()))
                .then(literal("list").requires(source -> canUseHopperCounters(carpetSubcommand))
                        .executes(context -> listCounters(context.getSource(), false)))
                .then(literal("realtime").requires(source -> canUseHopperCounters(carpetSubcommand))
                        .executes(context -> listCounters(context.getSource(), true)))
                .then(CreateCounterCommands.create())
                .then(yieldCommand(carpetSubcommand))
                .then(literal("reset")
                        .requires(source -> canUseHopperCounters(carpetSubcommand) && source.hasPermission(2))
                        .executes(context -> {
                            HopperCounter.resetAll(context.getSource().getServer());
                            return reply(context.getSource(), CarpetLanguage.forSource(context.getSource()).text("counter.reset_all"));
                        }));

        for (DyeColor color : DyeColor.values()) {
            command.then(literal(color.getName())
                    .requires(source -> canUseHopperCounters(carpetSubcommand))
                    .executes(context -> displayCounter(context.getSource(), color, false))
                    .then(literal("realtime").executes(context -> displayCounter(context.getSource(), color, true)))
                    .then(literal("reset")
                            .requires(source -> source.hasPermission(2))
                            .executes(context -> {
                                HopperCounter.getCounter(color).reset(context.getSource().getServer());
                                return reply(context.getSource(), CarpetLanguage.forSource(context.getSource())
                                        .text("counter.reset_color", color.getName()));
                            })));
        }
        return command.then(argument("colorSearch", StringArgumentType.word())
                .requires(source -> canUseHopperCounters(carpetSubcommand)).suggests((context, builder) -> {
            Stream<String> actions = context.getSource().hasPermission(2)
                    ? Stream.of("realtime", "reset") : Stream.of("realtime");
            return suggestMatches(Stream.concat(actions, Arrays.stream(DyeColor.values()).map(DyeColor::getName)), builder);
        }));
    }

    private static boolean canUseHopperCounters(boolean carpetSubcommand) {
        return carpetSubcommand || CarpetSettings.hopperCounters.value();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> yieldCommand(boolean carpetSubcommand) {
        return literal("yield")
                .requires(source -> canUseHopperCounters(carpetSubcommand))
                .executes(context -> YieldCalculator.yieldTutorial(context.getSource()))
                .then(literal("create")
                        .then(argument("position", BlockPosArgument.blockPos())
                                .then(argument("color", StringArgumentType.word())
                                        .suggests((context, builder) -> suggestMatches(
                                                Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder))
                                        .executes(context -> YieldCalculator.create(context.getSource(),
                                                BlockPosArgument.getBlockPos(context, "position"),
                                                StringArgumentType.getString(context, "color"), "1"))
                                        .then(argument("multiplier", StringArgumentType.greedyString())
                                                .executes(context -> YieldCalculator.create(context.getSource(),
                                                        BlockPosArgument.getBlockPos(context, "position"),
                                                        StringArgumentType.getString(context, "color"),
                                                        StringArgumentType.getString(context, "multiplier")))))))
                .then(literal("manual")
                        .then(argument("input", LongArgumentType.longArg(1))
                                .then(argument("color", StringArgumentType.word())
                                        .suggests((context, builder) -> suggestMatches(
                                                Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder))
                                        .executes(context -> YieldCalculator.manual(context.getSource(),
                                                LongArgumentType.getLong(context, "input"),
                                                StringArgumentType.getString(context, "color"), "1"))
                                        .then(argument("multiplier", StringArgumentType.greedyString())
                                                .executes(context -> YieldCalculator.manual(context.getSource(),
                                                        LongArgumentType.getLong(context, "input"),
                                                        StringArgumentType.getString(context, "color"),
                                                        StringArgumentType.getString(context, "multiplier")))))));
    }

    private static int itemCleanup(CommandSourceStack source) {
        if (ModList.get().isLoaded("create_cir_addition")) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.item_cleanup_cir"));
            return 0;
        }
        int count = cleanupCount(source, "item");
        reply(source, CarpetLanguage.forSource(source)
                .text("rules.item_cleanup_result", count).withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int experienceCleanup(CommandSourceStack source) {
        int orbs = cleanupCount(source, "experience_orb");
        int powerPoints = ModList.get().isLoaded("touhou_little_maid")
                ? cleanupCount(source, "touhou_little_maid:power_point") : 0;
        reply(source, CarpetLanguage.forSource(source)
                .text("rules.experience_cleanup_result", orbs, powerPoints)
                .withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int cleanupCount(CommandSourceStack source, String entityType) {
        var type = switch (entityType) {
            case "item" -> net.minecraft.world.entity.EntityType.ITEM;
            case "experience_orb" -> net.minecraft.world.entity.EntityType.EXPERIENCE_ORB;
            default -> {
                var id = net.minecraft.resources.ResourceLocation.tryParse(entityType);
                yield id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
            }
        };
        if (type == null) {
            return 0;
        }
        int before = 0;
        for (net.minecraft.server.level.ServerLevel level : source.getServer().getAllLevels()) {
            before += level.getEntities(type, net.minecraft.world.entity.Entity::isAlive).size();
        }
        source.getServer().getCommands().performPrefixedCommand(
                source.withSuppressedOutput().withPermission(4), "kill @e[type=" + entityType + "]");
        return before;
    }
    private static int mobcaps(CommandSourceStack source, ServerLevel level) {        for (Component line : ServerMetrics.mobcaps(level, CarpetLanguage.forSource(source))) {
            reply(source, line);
        }
        return 1;
    }

    private static int listCounters(CommandSourceStack source, boolean realtime) {
        for (Component line : HopperCounter.formatAll(source.getServer(), realtime, CarpetLanguage.forSource(source))) {
            reply(source, line);
        }
        return 1;
    }

    private static int displayCounter(CommandSourceStack source, DyeColor color, boolean realtime) {
        for (Component line : HopperCounter.getCounter(color).format(source.getServer(), realtime, CarpetLanguage.forSource(source))) {
            reply(source, line);
        }
        return 1;
    }

    static int reply(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
        return 1;
    }
}

