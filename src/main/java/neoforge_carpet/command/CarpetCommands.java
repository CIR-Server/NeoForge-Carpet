package neoforge_carpet.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.ServerMetrics;
import neoforge_carpet.metrics.lifetime.LifetimeCommands;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.rules.pvp.PvpRules;
import neoforge_carpet.script.ScriptCommand;
import neoforge_carpet.script.external.Carpet;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class CarpetCommands {
    private static final Set<String> REFRESHES_COMMANDS = Set.of(
            "commandSpawn", "commandLog", "commandProfile", "commandInfo", "commandPerimeterInfo",
            "commandDraw", "commandTrackAI", "commandLifeTime", "commandBot");
    private static final List<String> TOGGLE_VALUES = List.of("true", "false");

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
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Stream.concat(
                                        CarpetSettings.categories().stream(),
                                        CarpetSettings.rules().stream().map(rule -> rule.name)), builder))
                                .executes(context -> listRules(context.getSource(),
                                        StringArgumentType.getString(context, "tag")))))
                .then(literal("setDefault")
                        .requires(CarpetCommands::canEditRules)
                        .then(argument("rule", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        CarpetSettings.rules().stream().map(rule -> rule.name), builder))
                                .then(argument("value", StringArgumentType.greedyString())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                suggestionFor(context.getSource(), StringArgumentType.getString(context, "rule")),
                                                builder))
                                        .executes(context -> setDefault(context.getSource(),
                                                CarpetSettings.find(StringArgumentType.getString(context, "rule")),
                                                StringArgumentType.getString(context, "value"))))))
                .then(literal("removeDefault")
                        .requires(CarpetCommands::canEditRules)
                        .then(argument("rule", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        CarpetSettings.savedDefaults().stream().map(rule -> rule.name), builder))
                                .executes(context -> removeDefault(context.getSource(),
                                        CarpetSettings.find(StringArgumentType.getString(context, "rule"))))))
                .then(literal("tps")
                        .executes(context -> reply(context.getSource(),
                                ServerMetrics.tps(context.getSource().getServer()))))
                .then(literal("mobcaps")
                        .executes(context -> mobcaps(context.getSource(), context.getSource().getLevel()))
                        .then(argument("dimension", DimensionArgument.dimension())
                                .executes(context -> mobcaps(context.getSource(),
                                        DimensionArgument.getDimension(context, "dimension")))))
                .then(counter());
        for (Setting<?> rule : CarpetSettings.rules()) {
            carpet.then(ruleCommand(rule));
        }
        dispatcher.register(carpet);
        dispatcher.register(counter().requires(source -> CarpetSettings.hopperCounters.value()));
        LogCommands.register(dispatcher);
        LifetimeCommands.register(dispatcher);
        LanguageCommands.register(dispatcher);
        PlayerCommands.register(dispatcher);
        BotCommands.register(dispatcher);
        DrawCommands.register(dispatcher, event.getBuildContext());
        new DistanceCommands().register(dispatcher);
        ScriptCommand.register(dispatcher, event.getBuildContext());
    }

    private static boolean canUseCarpet(CommandSourceStack source) {
        return CarpetSettings.permits(source, CarpetSettings.carpetCommandPermissionLevel.value());
    }

    private static boolean canEditRules(CommandSourceStack source) {
        return canUseCarpet(source) && !CarpetSettings.locked();
    }
    public static Map<String, String> ruleValues() {
        Map<String, String> values = new java.util.LinkedHashMap<>();
        CarpetSettings.rules().forEach(rule -> values.put(rule.name, rule.asString()));
        return values;
    }

    private static int ruleOverview(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String version = ModList.get().getModContainerById(NeoForgeCarpet.MOD_ID).orElseThrow()
                .getModInfo().getVersion().toString();
        reply(source, Component.literal("NeoForge Carpet " + version + "  ")
                .append(menuLink(language, "rules.all", "/carpet list"))
                .append("  ").append(menuLink(language, "rules.defaults", "/carpet list defaults"))
                .append("  ").append(commandLink("[TPS]", "/carpet tps"))
                .append("  ").append(menuLink(language, "rules.mobcaps", "/carpet mobcaps"))
                .append("  ").append(menuLink(language, "rules.counter", "/carpet counter"))
                .append("  ").append(menuLink(language, "language.label", "/language")));
        MutableComponent categories = language.text("rules.categories");
        for (String category : CarpetSettings.categories()) {
            categories.append("  ").append(commandLink("[" + category + "]", "/carpet list " + category));
        }
        reply(source, categories);
        for (Setting<?> rule : CarpetSettings.nonDefault()) {
            reply(source, ruleSummary(rule, rule.asString()));
        }
        return 1;
    }

    private static int listRules(CommandSourceStack source, String query) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String search = query.strip().toLowerCase(Locale.ROOT);
        int matches = 0;
        for (Setting<?> rule : CarpetSettings.rules()) {
            if (search.isEmpty() || rule.name.toLowerCase(Locale.ROOT).contains(search)
                    || rule.categories.contains(search)
                    || language.string(rule.description).toLowerCase(Locale.ROOT).contains(search)) {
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
            count += reply(source, ruleSummary(rule, Setting.format(rule.startupValue())));
        }
        if (count == 0) {
            reply(source, language.text("rules.no_defaults"));
        }
        return count;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ruleCommand(Setting<?> rule) {
        var command = literal(rule.name)
                .executes(context -> showRule(context.getSource(), rule, false));
        if (rule.defaultValue instanceof Boolean) {
            return command.then(argument("enabled", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                    .requires(CarpetCommands::canEditRules)
                    .executes(context -> changeRule(context.getSource(), rule,
                            Boolean.toString(com.mojang.brigadier.arguments.BoolArgumentType.getBool(context, "enabled")))));
        }
        return command.then(argument("value", StringArgumentType.greedyString())
                .requires(CarpetCommands::canEditRules)
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(rule.suggestions(), builder))
                .executes(context -> changeRule(context.getSource(), rule,
                        StringArgumentType.getString(context, "value"))));
    }

    private static int changeRule(CommandSourceStack source, Setting<?> rule, String value) {
        if (!tryApplyRule(source, rule, value, false)) {
            return 0;
        }
        Carpet.ruleChanged(source, rule.name, value);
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
        refreshCommands(source, rule);
        reply(source, language.text("rules.default_removed", rule.name));
        return showRule(source, rule, false);
    }

    private static boolean tryApplyRule(CommandSourceStack source, Setting<?> rule, String value, boolean saveDefault) {
        try {
            if (rule == CarpetSettings.disablePVP) {
                PvpRules.changeDisableSetting(source.getServer(), CarpetSettings.disablePVP.parse(value), saveDefault);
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

    private static List<String> suggestionFor(CommandSourceStack source, String ruleName) {
        Setting<?> rule = CarpetSettings.find(ruleName);
        return rule == null ? List.of() : rule.suggestions();
    }

    private static MutableComponent ruleSummary(Setting<?> rule, String value) {
        return Component.empty().append(commandLink(rule.name, "/carpet " + rule.name))
                .append("  " + value);
    }

    private static int showRule(CommandSourceStack source, Setting<?> rule, boolean offerSave) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String current = rule.asString();
        MutableComponent details = ruleSummary(rule, current).append("  ")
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
    private static LiteralArgumentBuilder<CommandSourceStack> counter() {
        LiteralArgumentBuilder<CommandSourceStack> command = literal("counter")
                .executes(context -> listCounters(context.getSource(), false))
                .then(literal("realtime").executes(context -> listCounters(context.getSource(), true)))
                .then(literal("reset")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> {
                            HopperCounter.resetAll(context.getSource().getServer());
                            return reply(context.getSource(), CarpetLanguage.forSource(context.getSource()).text("counter.reset_all"));
                        }));

        for (DyeColor color : DyeColor.values()) {
            command.then(literal(color.getName())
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
        return command;
    }

    private static int mobcaps(CommandSourceStack source, ServerLevel level) {
        for (Component line : ServerMetrics.mobcaps(level, CarpetLanguage.forSource(source))) {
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
