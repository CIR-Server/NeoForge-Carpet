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
import neoforge_carpet.compat.RuleModRequirements.Group;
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
            "maxHealthBreakLimit", "stackableShulkerBoxes", "compressedEggs", "compressedPearl",
            "compressedBucket");
    private static final Set<String> REFRESHES_COMMANDS = Set.of(
            "commandSpawn", "commandLog", "commandProfile", "commandInfo", "commandPerimeterInfo",
            "commandDraw", "commandTrackAI", "commandLifeTime", "commandDynamicRemove", "commandDynamicQuery",
            "commandBot", "commandTick", "commandLocate", "commandSpark", "hopperCounters", "createTransferCounters",
            "cirCleanup", "cirForceCleanup", "cirSetHome",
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
                .then(ServerOwnerCommands.setOwner());
        registerRuleCommands(carpet);
        dispatcher.register(carpet);
        if (Group.FTB_TEAMS.loaded()) {
            dispatcher.register(literal("ftbteams").then(literal("joinDefaultTeam")
                    .requires(source -> source.getPlayer() != null)
                    .executes(context -> FtbTeamCommands.joinDefault(context.getSource()))));
        }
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
                reply(source, ruleSummary(Group.primary(rule), rule, rule.asString()));
            }
        }
        return 1;
    }

    private static int listRules(CommandSourceStack source, String query) {
        String[] parts = query.strip().toLowerCase(Locale.ROOT).split("\\s+", 2);
        Group group = Group.byId(parts[0]);
        return group == null ? listRules(source, Group.GENERAL, query)
                : listRules(source, group, parts.length > 1 ? parts[1] : "");
    }

    private static int listRules(CommandSourceStack source, Group group, String query) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String search = query.strip().toLowerCase(Locale.ROOT);
        int matches = 0;
        for (Setting<?> rule : CarpetSettings.rules()) {
            if ((group == Group.GENERAL || group.loaded() && group.contains(rule))
                    && RuleModRequirements.available(rule) && matchesRule(rule, language, search)) {
                matches += reply(source, ruleSummary(displayGroup(group, rule), rule, rule.asString()));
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
                count += reply(source, ruleSummary(Group.primary(rule), rule, Setting.format(rule.startupValue())));
            }
        }
        if (count == 0) {
            reply(source, language.text("rules.no_defaults"));
        }
        return count;
    }

    private enum Operation {
        QUERY("rules.current"), RULE("rules.changed"), SAVE("rules.default_set"), REMOVE("rules.default_removed");

        final String message;

        Operation(String message) {
            this.message = message;
        }
    }

    private static void registerRuleCommands(LiteralArgumentBuilder<CommandSourceStack> carpet) {
        var save = literal("setDefault").requires(CarpetCommands::canEditRules);
        var remove = literal("removeDefault").requires(CarpetCommands::canEditRules);
        for (Group group : Group.values()) {
            if (!group.loaded()) {
                continue;
            }
            for (String id : group.ids()) {
                var rules = group == Group.GENERAL ? carpet : literal(id)
                        .executes(context -> listRules(context.getSource(), group, ""));
                var defaults = group == Group.GENERAL ? save : literal(id);
                var resets = group == Group.GENERAL ? remove : literal(id);
                for (Setting<?> rule : CarpetSettings.rules()) {
                    if (group.contains(rule) && RuleModRequirements.available(rule)) {
                        rules.then(ruleCommand(group, rule));
                    }
                }
                if (group == Group.AE2) {
                    // Only the generator controls require level 4. Other AE2 rules use normal Carpet permissions.
                    rules.then(Ae2GeneratorCommands.command());
                }
                if (group == Group.FTB_TEAMS) {
                    rules.then(literal("removeDefaultTeam").requires(CarpetCommands::canEditRules)
                            .executes(context -> changeRule(context.getSource(), group,
                                    CarpetSettings.ftbDefaultTeam, "", Operation.REMOVE)));
                }
                // Keep typed literals for client command parsing and an argument for substring search.
                attachRuleArgument(rules, group, Operation.RULE);
                attachRuleArgument(defaults, group, Operation.SAVE);
                attachRuleArgument(resets, group, Operation.REMOVE);
                if (group != Group.GENERAL) {
                    carpet.then(rules);
                    save.then(defaults);
                    remove.then(resets);
                }
            }
        }
        carpet.then(save).then(remove);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ruleCommand(Group group, Setting<?> rule) {
        var command = literal(group.leaf(rule)).executes(context -> showRule(context.getSource(), group, rule, Operation.QUERY));
        if (rule == CarpetSettings.apothBossGuard) {
            command.then(literal("reload").requires(source -> source.hasPermission(2))
                    .executes(context -> BossCombatHandler.reload(context.getSource())));
        }
        if (rule.defaultValue instanceof Boolean) {
            return command.then(argument("enabled", BoolArgumentType.bool())
                    .requires(CarpetCommands::canEditRules)
                    .suggests((context, builder) -> suggestMatches(rule.suggestions().stream(), builder))
                    .executes(context -> changeRule(context.getSource(), group, rule,
                            Boolean.toString(BoolArgumentType.getBool(context, "enabled")), Operation.RULE)));
        }
        return command.then(argument("value", StringArgumentType.greedyString())
                .requires(CarpetCommands::canEditRules)
                .suggests((context, builder) -> rule == CarpetSettings.ftbDefaultTeam
                        ? FtbTeamCommands.suggestDefault(builder) : suggestMatches(rule.suggestions().stream(), builder))
                .executes(context -> changeRule(context.getSource(), group, rule,
                        StringArgumentType.getString(context, "value"), Operation.RULE)));
    }

    private static void attachRuleArgument(LiteralArgumentBuilder<CommandSourceStack> parent,
                                           Group group, Operation operation) {
        var nameArgument = argument("rule", StringArgumentType.word())
                .suggests((context, builder) -> suggestRules(context.getSource(), builder, group, operation));
        if (operation == Operation.RULE) {
            nameArgument.executes(context -> {
                Setting<?> rule = findRule(context, group);
                if (rule == null) {
                    return listRules(context.getSource(), group, StringArgumentType.getString(context, "rule"));
                }
                return showRule(context.getSource(), displayGroup(group, rule), rule, Operation.QUERY);
            });
        }
        if (operation == Operation.REMOVE) {
            nameArgument.executes(context -> changeRule(context.getSource(), group, findRule(context, group),
                    "", operation));
        } else {
            nameArgument.then(argument("value", StringArgumentType.greedyString())
                    .requires(CarpetCommands::canEditRules)
                    .suggests((context, builder) -> {
                        Setting<?> rule = findRule(context, group);
                        if (rule == CarpetSettings.ftbDefaultTeam) {
                            return FtbTeamCommands.suggestDefault(builder);
                        }
                        return rule == null ? builder.buildFuture() : suggestMatches(rule.suggestions().stream(), builder);
                    })
                    .executes(context -> {
                        if (group == Group.GENERAL) {
                            Group requested = Group.byId(StringArgumentType.getString(context, "rule"));
                            if (requested != null && !requested.loaded()) {
                                context.getSource().sendFailure(CarpetLanguage.forSource(context.getSource())
                                        .text(requested.missingMessage()));
                                return 0;
                            }
                        }
                        return changeRule(context.getSource(), group, findRule(context, group),
                                StringArgumentType.getString(context, "value"), operation);
                    }));
        }
        parent.then(nameArgument);
    }

    private static Setting<?> findRule(CommandContext<CommandSourceStack> context, Group group) {
        String name = StringArgumentType.getString(context, "rule");
        if (group == Group.GENERAL) {
            // Existing scripts and command blocks may still use the original flat config key.
            Setting<?> rule = CarpetSettings.find(name);
            if (rule == CarpetSettings.commandSpark && !RuleModRequirements.available(rule)) return null;
            return rule == CarpetSettings.apothBossGuard && !BossCombatHandler.available() ? null : rule;
        }
        if (group == Group.INFERNAL && name.equalsIgnoreCase("maxHealth")) {
            return CarpetSettings.maxHealthBreakLimit;
        }
        for (Setting<?> rule : CarpetSettings.rules()) {
            if (group.contains(rule) && group.leaf(rule).equalsIgnoreCase(name)) {
                return rule;
            }
        }
        return null;
    }

    private static Group displayGroup(Group group, Setting<?> rule) {
        return group == Group.GENERAL ? Group.primary(rule) : group;
    }

    private static Stream<String> visibleCategories() {
        return CarpetSettings.categories().stream()
                .filter(category -> Group.byId(category) == null || Group.byId(category).loaded());
    }

    private static int changeRule(CommandSourceStack source, Group group, Setting<?> rule, String value,
                                  Operation operation) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (rule == null) {
            source.sendFailure(language.text("rules.unknown_rule"));
            return 0;
        }
        group = displayGroup(group, rule);
        if (operation == Operation.REMOVE) {
            value = rule.formattedDefault();
        }
        if (!tryApplyRule(source, rule, value, operation != Operation.RULE)) {
            return 0;
        }
        // Scarpet listens for the stable config key. Chat uses the public command path.
        Carpet.ruleChanged(source, rule.name, rule == CarpetSettings.ftbDefaultTeam ? rule.asString() : value);
        announceRuleChange(source, rule, group.path(rule));
        refreshCommands(source, rule);
        int result = showRule(source, group, rule, operation);
        if (rule == CarpetSettings.ae2SpatialAnchorNoSpawning && CarpetSettings.ae2SpatialAnchorNoSpawning.value()) {
            reply(source, language.text("rules.ae2_anchor_ai_warning")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        }
        return result;
    }

    private static void announceRuleChange(CommandSourceStack source, Setting<?> rule, String path) {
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
                            .text("rules.announce_change", actor, path, rule.asString())
                            .withStyle(ChatFormatting.YELLOW));
            player.sendSystemMessage(message);
        }
    }

    private static boolean applyInvaderModEquipment(CommandSourceStack source, Setting<String> rule,
                                                    String value, boolean saveDefault) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String raw = value.strip();
        if (raw.startsWith("[")) {
            // Buttons replay the full list. Never treat a stale snapshot as a new mod ID.
            if (!raw.equals(rule.value())) {
                source.sendFailure(language.text("rules.invalid_value", Group.APOTH.path(rule), value));
                return false;
            }
        } else if (!raw.equals("false") && !raw.equals("true")) {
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
            source.sendFailure(language.text("rules.invalid_value", Group.primary(rule).path(rule), value));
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
        if (!canEditRule(source, rule)) {
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.rule_permission_denied", Group.primary(rule).path(rule)));
            return false;
        }
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && CLIENT_REQUIRED_RULES.contains(rule.name) && clientFeatureEnabled(rule, value)
                && !ClientVersionTracker.compatible(player)) {
            source.sendFailure(CarpetLanguage.forSource(source).text(ClientVersionTracker.failureKey(player))
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!RuleModRequirements.canConfigure(rule)) {
            String key = Group.primary(rule).missingMessage();
            if (rule == CarpetSettings.commandSpark) {
                key = "rules.spark_required";
            } else if (rule == CarpetSettings.apothInvaderCataclysmDisabled) {
                key = "rules.cataclysm_invader_required";
            } else if (rule == CarpetSettings.ceiGemCutAllowance && Group.CEI.loaded()) {
                key = "rules.apoth_required";
            }
            source.sendFailure(CarpetLanguage.forSource(source).text(key));
            return false;
        }
        if (rule == CarpetSettings.ftbDefaultTeam) {
            return FtbTeamCommands.setDefault(source, value, saveDefault);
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
            source.sendFailure(CarpetLanguage.forSource(source).text("rules.invalid_value", Group.primary(rule).path(rule), value));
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

    private static CompletableFuture<Suggestions> suggestRules(CommandSourceStack source, SuggestionsBuilder builder,
                                                                 Group group, Operation operation) {
        String query = builder.getRemainingLowerCase();
        if (group == Group.GENERAL && operation == Operation.RULE) {
            Stream<String> commands = Stream.of("list", "version", "check", "tps", "mobcaps", "counter");
            if (canEditRules(source)) {
                commands = Stream.concat(commands, Stream.of("setDefault", "removeDefault"));
            }
            commands.filter(name -> name.toLowerCase(Locale.ROOT).contains(query)).forEach(builder::suggest);
        }
        for (Setting<?> rule : CarpetSettings.rules()) {
            if (!RuleModRequirements.available(rule) || operation == Operation.REMOVE && !rule.hasSavedDefault()) {
                continue;
            }
            if (group.contains(rule)) {
                String leaf = group.leaf(rule);
                if (leaf.toLowerCase(Locale.ROOT).contains(query)) {
                    builder.suggest(leaf);
                }
            } else if (group == Group.GENERAL && !query.isEmpty()) {
                // Typing a fragment at the root still finds namespaced rules.
                Group owner = Group.primary(rule);
                if (owner.leaf(rule).toLowerCase(Locale.ROOT).contains(query)
                        || rule.name.toLowerCase(Locale.ROOT).contains(query)
                        && owner.ids().stream().noneMatch(id -> id.startsWith(query))) {
                    builder.suggest(owner.path(rule));
                }
            }
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestRuleSearch(CommandContext<CommandSourceStack> context,
                                                                     SuggestionsBuilder builder) {
        String query = builder.getRemainingLowerCase().strip();
        CarpetLanguage language = CarpetLanguage.forSource(context.getSource());
        if ("defaults".contains(query)) {
            builder.suggest("defaults");
        }
        visibleCategories().filter(category -> category.contains(query)).forEach(builder::suggest);
        for (Group group : Group.values()) {
            if (group != Group.GENERAL && group.loaded()) {
                group.ids().stream().filter(id -> id.contains(query)).forEach(builder::suggest);
            }
        }
        String[] parts = query.split("\\s+", 2);
        Group group = Group.byId(parts[0]);
        for (Setting<?> rule : CarpetSettings.rules()) {
            if (!RuleModRequirements.available(rule)) {
                continue;
            }
            if (group != null) {
                if (group.loaded() && group.contains(rule)
                        && (parts.length == 1 || matchesRule(rule, language, parts[1]))) {
                    builder.suggest(group.path(rule));
                }
            } else if (matchesRule(rule, language, query)) {
                builder.suggest(Group.primary(rule).path(rule));
            }
        }
        return builder.buildFuture();
    }

    private static boolean matchesRule(Setting<?> rule, CarpetLanguage language, String search) {
        return rule.name.toLowerCase(Locale.ROOT).contains(search) || rule.categories.contains(search)
                || Group.primary(rule).path(rule).toLowerCase(Locale.ROOT).contains(search)
                || language.string(rule.description).toLowerCase(Locale.ROOT).contains(search);
    }

    private static CompletableFuture<Suggestions> suggestMatches(Stream<String> candidates, SuggestionsBuilder builder) {
        String query = builder.getRemainingLowerCase();
        candidates.filter(name -> name.toLowerCase(Locale.ROOT).contains(query)).forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static MutableComponent ruleSummary(Group group, Setting<?> rule, String value) {
        String path = group.path(rule);
        return Component.empty().append(commandLink(path, "/carpet " + path)).append("  " + value);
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

    private static int showRule(CommandSourceStack source, Group group, Setting<?> rule, Operation operation) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String path = group.path(rule);
        String current = rule.asString();
        MutableComponent details = language.text(operation.message,
                commandLink(path, "/carpet " + path), current, Setting.format(rule.startupValue()),
                language.string(rule.description));
        MutableComponent warning = ruleWarning(rule, language);
        if (warning != null) {
            details.append("  ").append(warning);
        }
        if (canEditRule(source, rule) && RuleModRequirements.canConfigure(rule)) {
            details.append(language.text("rules.quick_set"));
            String separator = language.string("rules.quick_separator");
            for (String value : rule.suggestions()) {
                details.append(commandLink("[" + value + "]", "/carpet " + path + " " + value)).append(separator);
            }
            details.append(menuLink(language, "rules.set_default", "/carpet setDefault " + path + " " + current));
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

