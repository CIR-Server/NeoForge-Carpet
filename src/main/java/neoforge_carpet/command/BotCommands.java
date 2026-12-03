package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.BotRoster;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BiFunction;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

final class BotCommands {
    private static final int PAGE_SIZE = 8;

    private BotCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("bot")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandBot))
                .executes(context -> list(context, false, 1))
                .then(literal("list").executes(context -> list(context, false, 1))
                        .then(argument("page", IntegerArgumentType.integer(1))
                                .executes(context -> list(context, false, IntegerArgumentType.getInteger(context, "page")))))
                .then(literal("add").then(argument("player", EntityArgument.player())
                        .then(argument("description", StringArgumentType.greedyString()).executes(BotCommands::save))))
                .then(literal("load").then(botName().executes(BotCommands::load)))
                .then(literal("remove").then(botName().executes(BotCommands::remove)))
                .then(literal("group").executes(context -> list(context, true, 1))
                        .then(literal("list").executes(context -> list(context, true, 1))
                                .then(argument("page", IntegerArgumentType.integer(1))
                                        .executes(context -> list(context, true, IntegerArgumentType.getInteger(context, "page")))))
                        .then(literal("create").then(argument("group", StringArgumentType.string())
                                .executes(context -> changeGroup(context, BotRoster::createGroup, "group_created"))))
                        .then(literal("remove")
                                .then(groupName().executes(context -> changeGroup(context, BotRoster::removeGroup, "group_removed")))
                                .then(botName().then(groupName().executes(context -> changeMember(context, false)))))
                        .then(literal("add").then(botName().then(groupName().executes(context -> changeMember(context, true)))))
                        .then(literal("info").then(groupName().executes(BotCommands::groupInfo)))
                        .then(literal("load").then(groupName().executes(context -> handleGroup(context, true))))
                        .then(literal("unload").then(groupName().executes(context -> handleGroup(context, false))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> botName() {
        return argument("bot", StringArgumentType.word()).suggests((context, builder) ->
                SharedSuggestionProvider.suggest(roster(context).botNames(), builder));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> groupName() {
        return argument("group", StringArgumentType.string()).suggests((context, builder) ->
                SharedSuggestionProvider.suggest(roster(context).groupNames().stream()
                        .map(StringArgumentType::escapeIfRequired), builder));
    }

    private static int save(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = EntityArgument.getPlayer(context, "player");
        String name = player.getScoreboardName();
        if (!(player instanceof CarpetPlayer bot)
                || !roster(context).saveBot(bot, StringArgumentType.getString(context, "description"))) {
            return failure(context, "cannot_save", name);
        }
        return reply(context, "saved", name);
    }

    private static int load(CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "bot");
        CarpetPlayer bot = roster(context).loadBot(context.getSource(), name);
        return bot == null ? failure(context, "cannot_load", name) : reply(context, "loaded", bot.getScoreboardName());
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "bot");
        return roster(context).removeBot(name) ? reply(context, "removed", name) : failure(context, "missing", name);
    }

    private static int list(CommandContext<CommandSourceStack> context, boolean groups, int page) {
        BotRoster roster = roster(context);
        List<String> names = groups ? roster.groupNames() : roster.botNames();
        int pages = Math.max(1, (names.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page > pages) {
            return failure(context, "page_range", pages);
        }
        reply(context, groups ? "group_list" : "list", page, pages);
        int start = (page - 1) * PAGE_SIZE;
        for (String name : names.subList(start, Math.min(start + PAGE_SIZE, names.size()))) {
            if (groups) {
                CarpetCommands.reply(context.getSource(), Component.literal(name));
            } else {
                reply(context, "entry", name, roster.description(name));
            }
        }
        return 1;
    }

    private static int changeGroup(CommandContext<CommandSourceStack> context,
                                   BiFunction<BotRoster, String, Boolean> change, String successKey) {
        String group = StringArgumentType.getString(context, "group");
        return change.apply(roster(context), group) ? reply(context, successKey, group)
                : failure(context, "group_unchanged", group);
    }

    private static int changeMember(CommandContext<CommandSourceStack> context, boolean add) {
        String name = StringArgumentType.getString(context, "bot");
        String group = StringArgumentType.getString(context, "group");
        return roster(context).changeGroup(name, group, add)
                ? reply(context, add ? "group_added" : "group_member_removed", name, group)
                : failure(context, "group_unchanged", group);
    }

    private static int groupInfo(CommandContext<CommandSourceStack> context) {
        String group = StringArgumentType.getString(context, "group");
        List<String> names = roster(context).members(group);
        if (names == null) {
            return failure(context, "group_missing", group);
        }
        reply(context, "group_info", group, names.size());
        for (String name : names) {
            CarpetCommands.reply(context.getSource(), Component.literal(name));
        }
        return 1;
    }

    private static int handleGroup(CommandContext<CommandSourceStack> context, boolean load) {
        String group = StringArgumentType.getString(context, "group");
        BotRoster roster = roster(context);
        List<String> names = roster.members(group);
        if (names == null) {
            return failure(context, "group_missing", group);
        }
        int changed = 0;
        var source = context.getSource();
        for (String name : names) {
            boolean success = load ? roster.loadBot(source, name) != null : roster.unloadBot(source.getServer(), name);
            if (success) changed++;
        }
        reply(context, load ? "group_loaded" : "group_unloaded", group, changed, names.size());
        return changed;
    }

    private static BotRoster roster(CommandContext<CommandSourceStack> context) {
        return BotRoster.get(context.getSource().getServer());
    }

    private static int reply(CommandContext<CommandSourceStack> context, String key, Object... values) {
        var source = context.getSource();
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("bot." + key, values));
    }

    private static int failure(CommandContext<CommandSourceStack> context, String key, Object... values) {
        var source = context.getSource();
        source.sendFailure(CarpetLanguage.forSource(source).text("bot." + key, values));
        return 0;
    }
}
