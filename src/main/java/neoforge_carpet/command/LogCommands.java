package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import neoforge_carpet.compat.CirStorageSyncStats;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static neoforge_carpet.command.CarpetCommands.commandLink;
import static neoforge_carpet.command.CarpetCommands.menuLink;
import static neoforge_carpet.command.CarpetCommands.reply;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /log command, ported from Carpet: NeoForged 1.0.8's {@code commands/LogCommand} (MIT)
 * and adapted to the local {@link MetricsHud} subscription store and CarpetLanguage.
 *
 * <p>The root node is gated by {@code commandLog}; a permitted source may also subscribe
 * any online player with {@code /log <logger> <option> <player>} and clear their
 * subscriptions with {@code /log clear <player>}.</p>
 */
final class LogCommands {
    private LogCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = literal("log")
                .requires(source -> CarpetSettings.permits(source, CarpetSettings.commandLog.value()))
                .executes(context -> listLogs(context.getSource()))
                .then(literal("clear")
                        .executes(context -> clearAll(context.getSource(), requirePlayer(context.getSource())))
                        .then(argument("player", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        context.getSource().getOnlinePlayerNames(), builder))
                                .executes(context -> clearAll(context.getSource(), requireOnlinePlayer(context.getSource(),
                                        StringArgumentType.getString(context, "player"))))))
                .then(argument("log name", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(loggerNames(), builder))
                        .executes(context -> toggle(context.getSource(), requirePlayer(context.getSource()),
                                requireLogger(context.getSource(), StringArgumentType.getString(context, "log name"))))
                        .then(literal("clear")
                                .executes(context -> unsubscribe(context.getSource(), requirePlayer(context.getSource()),
                                        requireLogger(context.getSource(), StringArgumentType.getString(context, "log name")))))
                        .then(argument("option", StringArgumentType.string())
                                .suggests((context, builder) -> {
                                    Kind kind = MetricsHud.kindByName(StringArgumentType.getString(context, "log name"));
                                    return SharedSuggestionProvider.suggest(
                                            kind == null ? List.of() : List.of(kind.options()), builder);
                                })
                                .executes(context -> subscribe(context.getSource(), requirePlayer(context.getSource()),
                                        StringArgumentType.getString(context, "log name"),
                                        StringArgumentType.getString(context, "option")))
                                .then(argument("player", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                context.getSource().getOnlinePlayerNames(), builder))
                                        .executes(context -> subscribe(context.getSource(),
                                                requireOnlinePlayer(context.getSource(), StringArgumentType.getString(context, "player")),
                                                StringArgumentType.getString(context, "log name"),
                                                StringArgumentType.getString(context, "option"))))));
        // Literal aliases keep the documented command names (/log tps, /log mobcaps end, ...)
        // working alongside the generic logger-name argument.
        for (Kind kind : MetricsHud.kinds()) {
            root.then(literalLogger(kind));
        }
        dispatcher.register(root);
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> literalLogger(Kind kind) {
        var node = literal(kind.commandName())
                .executes(context -> toggle(context.getSource(), requirePlayer(context.getSource()), kind))
                .then(literal("clear")
                        .executes(context -> unsubscribe(context.getSource(), requirePlayer(context.getSource()), kind)));
        for (String option : kind.options()) {
            node.then(literal(option)
                    .executes(context -> subscribe(context.getSource(), requirePlayer(context.getSource()),
                            kind.commandName(), option))
                    .then(argument("player", StringArgumentType.word())
                            .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                    context.getSource().getOnlinePlayerNames(), builder))
                            .executes(context -> subscribe(context.getSource(),
                                    requireOnlinePlayer(context.getSource(), StringArgumentType.getString(context, "player")),
                                    kind.commandName(), option))));
        }
        if (kind.hasOptions()) {
            node.then(argument("option", StringArgumentType.string())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of(kind.options()), builder))
                    .executes(context -> subscribe(context.getSource(), requirePlayer(context.getSource()),
                            kind.commandName(), StringArgumentType.getString(context, "option")))
                    .then(argument("player", StringArgumentType.word())
                            .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                    context.getSource().getOnlinePlayerNames(), builder))
                            .executes(context -> subscribe(context.getSource(),
                                    requireOnlinePlayer(context.getSource(), StringArgumentType.getString(context, "player")),
                                    kind.commandName(), StringArgumentType.getString(context, "option")))));
        }
        return node;
    }

    private static int listLogs(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = requirePlayer(source);
        CarpetLanguage language = CarpetLanguage.forPlayer(player);
        reply(source, language.text("log.title").append("  ")
                .append(menuLink(language, "log.clear_all", "/log clear")));
        reply(source, language.text("log.available"));
        for (Kind kind : MetricsHud.kinds()) {
            String option = MetricsHud.subscriptionOption(player, kind);
            MutableComponent line = statusLabel(language, kind.commandName(), displayOption(language, kind, option))
                    .append("  ");
            if (kind.hasOptions()) {
                for (String candidate : kind.options()) {
                    boolean active = option != null && option.equalsIgnoreCase(candidate);
                    line.append(active
                            ? Component.literal("[" + candidate + "]").withStyle(ChatFormatting.GREEN)
                            : commandLink("[" + candidate + "]", "/log " + kind.commandName() + " " + candidate))
                            .append("  ");
                }
                if (kind == Kind.COUNTER) {
                    line.append(Component.literal("[" + language.string("log.choose_colors") + "]")
                            .withStyle(style -> style.withColor(ChatFormatting.AQUA)
                                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/log counter "))))
                            .append("  ");
                }
                line.append(option == null
                        ? menuLink(language, "log.subscribe", "/log " + kind.commandName())
                        : menuLink(language, "log.unsubscribe", "/log " + kind.commandName() + " clear"));
            } else {
                line.append(option == null
                        ? menuLink(language, "log.subscribe", "/log " + kind.commandName())
                        : menuLink(language, "log.unsubscribe", "/log " + kind.commandName() + " clear"));
            }
            reply(source, line);
        }
        return 1;
    }

    private static int toggle(CommandSourceStack source, ServerPlayer player, Kind kind) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (MetricsHud.isSubscribed(player, kind)) {
            MetricsHud.unsubscribe(player, kind);
            return reply(source, language.text("log.disabled", kind.commandName()));
        }
        if (!canSubscribe(source, kind)) {
            return 0;
        }
        String option = inheritedMobcapsOption(player, kind);
        MetricsHud.subscribe(player, kind, option);
        return reply(source, enabledMessage(language, kind, option));
    }

    /**
     * Switching mobcaps styles keeps the dimension selected for the other style, matching
     * the previous implementation where both styles shared one dimension.
     */
    private static String inheritedMobcapsOption(ServerPlayer player, Kind kind) {
        if (kind == Kind.MOBCAPS || kind == Kind.CARPET_LEGACY_MOBCAPS) {
            Kind other = kind == Kind.MOBCAPS ? Kind.CARPET_LEGACY_MOBCAPS : Kind.MOBCAPS;
            String inherited = MetricsHud.subscriptionOption(player, other);
            if (inherited != null) {
                return inherited;
            }
        }
        return kind.defaultOption();
    }

    /** Shows the mobcaps dimension as a resource id, like the previous menu did. */
    private static String displayOption(CarpetLanguage language, Kind kind, String option) {
        if (option == null) {
            return null;
        }
        if (kind == Kind.MOBCAPS || kind == Kind.CARPET_LEGACY_MOBCAPS) {
            return switch (option) {
                case "overworld" -> "minecraft:overworld";
                case "nether" -> "minecraft:the_nether";
                case "end" -> "minecraft:the_end";
                default -> language.string("log.dynamic");
            };
        }
        return option;
    }

    private static int subscribe(CommandSourceStack source, ServerPlayer player, String loggerName, String rawOption)
            throws CommandSyntaxException {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        Kind kind = requireLogger(source, loggerName);
        if (!canSubscribe(source, kind)) {
            return 0;
        }
        String option = normalizeOption(language, kind, rawOption);
        MetricsHud.subscribe(player, kind, option);
        if (player == source.getPlayer()) {
            return reply(source, enabledMessage(language, kind, option));
        }
        String name = player.getGameProfile().getName();
        return reply(source, kind.hasOptions()
                ? language.text("log.subscribed_to_option", name, kind.commandName(), option)
                : language.text("log.subscribed_to", name, kind.commandName()));
    }

    private static boolean canSubscribe(CommandSourceStack source, Kind kind) {
        if (kind != Kind.CIR_STORAGE_SYNC || CirStorageSyncStats.available()) {
            return true;
        }
        String key = ModList.get().isLoaded("create_cir_addition") ? "cir.storage_sync_unavailable" : "rules.cir_required";
        source.sendFailure(CarpetLanguage.forSource(source).text(key));
        return false;
    }

    private static int unsubscribe(CommandSourceStack source, ServerPlayer player, Kind kind) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        MetricsHud.unsubscribe(player, kind);
        if (player == source.getPlayer()) {
            return reply(source, language.text("log.disabled", kind.commandName()));
        }
        return reply(source, language.text("log.unsubscribed_from",
                player.getGameProfile().getName(), kind.commandName()));
    }

    private static int clearAll(CommandSourceStack source, ServerPlayer player) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        MetricsHud.clearPlayer(player);
        if (player == source.getPlayer()) {
            return reply(source, language.text("log.disabled_all"));
        }
        return reply(source, language.text("log.unsubscribed_all", player.getGameProfile().getName()));
    }

    private static Component enabledMessage(CarpetLanguage language, Kind kind, String option) {
        String optionKey = switch (kind) {
            case TNT, EXPLOSIONS, FALLING_BLOCKS, PROJECTILES -> "log.enabled_chat_option";
            default -> "log.enabled_option";
        };
        return kind.hasOptions()
                ? language.text(optionKey, kind.commandName(), option)
                : language.text("log.enabled", kind.commandName());
    }

    private static Kind requireLogger(CommandSourceStack source, String name) throws CommandSyntaxException {
        Kind kind = MetricsHud.kindByName(name);
        if (kind == null) {
            throw new SimpleCommandExceptionType(
                    CarpetLanguage.forSource(source).text("log.unknown_logger", name)).create();
        }
        return kind;
    }

    private static ServerPlayer requirePlayer(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            throw new SimpleCommandExceptionType(
                    CarpetLanguage.forSource(source).text("log.players_only")).create();
        }
        return player;
    }

    private static ServerPlayer requireOnlinePlayer(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getServer().getPlayerList().getPlayerByName(name);
        if (player == null) {
            throw new SimpleCommandExceptionType(
                    CarpetLanguage.forSource(source).text("log.no_player", name)).create();
        }
        return player;
    }

    private static String normalizeOption(CarpetLanguage language, Kind kind, String option)
            throws CommandSyntaxException {
        if (kind == Kind.COUNTER) {
            return parseColors(option, language).stream().map(DyeColor::getName).collect(Collectors.joining(","));
        }
        if (kind == Kind.PATHFINDING) {
            try {
                int milliseconds = Integer.parseInt(option);
                if (milliseconds >= 0) {
                    return Integer.toString(milliseconds);
                }
            } catch (NumberFormatException ignored) {
                // Use the regular logger option error for invalid thresholds.
            }
        }
        if (kind.hasOptions()) {
            for (String candidate : kind.options()) {
                if (candidate.equalsIgnoreCase(option)) {
                    return candidate;
                }
            }
        }
        throw new SimpleCommandExceptionType(
                language.text("log.invalid_option", option, kind.commandName())).create();
    }

    private static List<DyeColor> parseColors(String option, CarpetLanguage language) throws CommandSyntaxException {
        var colors = new LinkedHashSet<DyeColor>();
        for (String name : option.split(",", -1)) {
            String trimmed = name.strip();
            DyeColor color = DyeColor.byName(trimmed.toLowerCase(Locale.ROOT), null);
            if (color == null) {
                throw new SimpleCommandExceptionType(language.text("log.invalid_color", trimmed)).create();
            }
            colors.add(color);
        }
        return new ArrayList<>(colors);
    }

    private static List<String> loggerNames() {
        return MetricsHud.kinds().stream().map(Kind::commandName).toList();
    }

    private static MutableComponent statusLabel(CarpetLanguage language, String logger, String option) {
        if (option == null) {
            return language.text("log.status_off", logger);
        }
        if (option.isEmpty()) {
            return language.text("log.status_on", logger);
        }
        return language.text("log.status_option", logger, option);
    }
}
